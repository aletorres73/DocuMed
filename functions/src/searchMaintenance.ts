import {logger} from "firebase-functions";
import {onDocumentWritten} from "firebase-functions/v2/firestore";
import {onCall, HttpsError} from "firebase-functions/v2/https";
import type {QueryDocumentSnapshot} from "firebase-admin/firestore";
import {db} from "./firebase";
import {generateSearchTerms} from "./searchTerms";

export type DocumentData = Record<string, unknown>;
export type SearchDocument = QueryDocumentSnapshot<DocumentData>;
export type CollectionType = "user" | "tenant" | "client" | "appointment" | "payment";

const BATCH_SIZE = 400;

const stringFields = {
  user: ["name", "lastName", "email", "uid", "appType"],
  tenant: ["businessName", "businessCategory", "ownerId"],
  client: ["fullName", "phone", "identification"],
  appointment: ["clientName", "notes", "status"],
  payment: ["clientName", "concept", "method"],
} as const;

function value(data: DocumentData, ...keys: string[]): unknown {
  return keys
    .map((key) => data[key])
    .find((candidate) => candidate !== null && candidate !== undefined);
}

export function audit(
  data: DocumentData,
  collection: CollectionType
): DocumentData {
  const patch: DocumentData = {};
  for (const key of stringFields[collection]) {
    if (data[key] === null || data[key] === undefined) patch[key] = "";
  }
  return patch;
}

export function termsFor(
  data: DocumentData,
  documentId: string,
  collection: CollectionType
): string[] {
  if (collection === "user") {
    return generateSearchTerms(
      String(value(data, "name") ?? ""),
      String(value(data, "lastName") ?? ""),
      String(value(data, "email") ?? ""),
      String(value(data, "uid") ?? documentId),
      documentId
    );
  }
  if (collection === "tenant") {
    return generateSearchTerms(
      String(value(data, "businessName") ?? ""),
      String(value(data, "tenantId") ?? documentId),
      documentId
    );
  }
  if (collection === "client") {
    return generateSearchTerms(
      String(value(data, "fullName") ?? ""),
      String(value(data, "phone") ?? ""),
      String(value(data, "identification") ?? ""),
      String(value(data, "clientId") ?? documentId),
      documentId
    );
  }
  if (collection === "appointment") {
    return generateSearchTerms(
      String(value(data, "clientName") ?? ""),
      String(value(data, "notes") ?? ""),
      String(value(data, "appointmentId") ?? documentId),
      documentId
    );
  }
  return generateSearchTerms(
    String(value(data, "clientName") ?? ""),
    String(value(data, "concept") ?? ""),
    String(value(data, "paymentId") ?? documentId),
    documentId
  );
}

export function arraysEqual(left: unknown, right: string[]): boolean {
  return Array.isArray(left) &&
    left.length === right.length &&
    left.every((term, index) => term === right[index]);
}

async function commitBatch(
  writes: Array<{
    snapshot: SearchDocument;
    collection: CollectionType;
  }>
): Promise<number> {
  if (writes.length === 0) return 0;
  const batch = db.batch();
  let pending = 0;
  for (const {snapshot, collection} of writes) {
    const data = snapshot.data();
    const patch = audit(data, collection);
    const searchTerms = termsFor({...data, ...patch}, snapshot.id, collection);
    if (!arraysEqual(data.searchTerms, searchTerms) && !arraysEqual(data.searchKeywords, searchTerms)) {
      patch.searchTerms = searchTerms;
      if (collection === "client") {
        patch.searchKeywords = searchTerms;
      }
    }
    if (Object.keys(patch).length === 0) continue;
    batch.set(snapshot.ref, patch, {merge: true});
    pending++;
  }
  if (pending === 0) return 0;
  try {
    await batch.commit();
    return pending;
  } catch (error) {
    logger.error("Error al procesar un lote de backfill", error);
    return 0;
  }
}

export async function processSnapshots(
  snapshots: SearchDocument[],
  collection: CollectionType
): Promise<number> {
  let processed = 0;
  for (let index = 0; index < snapshots.length; index += BATCH_SIZE) {
    processed += await commitBatch(
      snapshots
        .slice(index, index + BATCH_SIZE)
        .map((snapshot) => ({snapshot, collection}))
    );
  }
  return processed;
}

async function maintainDocument(
  snapshot: SearchDocument,
  collection: CollectionType
): Promise<void> {
  const data = snapshot.data();
  const patch = audit(data, collection);
  const searchTerms = termsFor({...data, ...patch}, snapshot.id, collection);
  if (!arraysEqual(data.searchTerms, searchTerms) && !arraysEqual(data.searchKeywords, searchTerms)) {
    patch.searchTerms = searchTerms;
    if (collection === "client") {
      patch.searchKeywords = searchTerms;
    }
  }
  if (Object.keys(patch).length > 0) {
    await snapshot.ref.set(patch, {merge: true});
  }
}

function getAfter(event: {
  data?: { after: { exists: boolean } };
}): SearchDocument | null {
  const after = event.data?.after;
  return after?.exists ? after as SearchDocument : null;
}

export const maintainUsers = onDocumentWritten(
  "users/{uid}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "user");
  }
);

export const maintainTenants = onDocumentWritten(
  "tenants/{tenantId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "tenant");
  }
);

export const maintainClients = onDocumentWritten(
  "tenants/{tenantId}/clients/{clientId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "client");
  }
);

export const maintainAppointments = onDocumentWritten(
  "tenants/{tenantId}/appointments/{appointmentId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "appointment");
  }
);

export const maintainPayments = onDocumentWritten(
  "tenants/{tenantId}/payments/{paymentId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "payment");
  }
);

export const backfillSearchTerms = onCall(
  {timeoutSeconds: 540, memory: "1GiB"},
  async (request) => {
    const isAdmin = request.auth?.token.admin === true;
    if (!request.auth?.uid || !isAdmin) {
      throw new HttpsError(
        "permission-denied",
        "Se requiere el claim de administrador."
      );
    }

    const [users, tenants, clients, appointments, payments] =
      await Promise.all([
        db.collection("users").where("searchTerms", "==", []).get(),
        db.collection("tenants").where("searchTerms", "==", []).get(),
        db.collectionGroup("clients").where("searchKeywords", "==", []).get(),
        db.collectionGroup("appointments").where("searchTerms", "==", []).get(),
        db.collectionGroup("payments").where("searchTerms", "==", []).get(),
      ]);

    const processed = {
      users: await processSnapshots(users.docs, "user"),
      tenants: await processSnapshots(tenants.docs, "tenant"),
      clients: await processSnapshots(clients.docs, "client"),
      appointments: await processSnapshots(appointments.docs, "appointment"),
      payments: await processSnapshots(payments.docs, "payment"),
    };
    return {
      processed,
      total: processed.users + processed.tenants + processed.clients +
        processed.appointments + processed.payments,
    };
  }
);
