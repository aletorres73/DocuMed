import {logger} from "firebase-functions";
import {onDocumentWritten} from "firebase-functions/v2/firestore";
import {onCall, HttpsError} from "firebase-functions/v2/https";
import type {QueryDocumentSnapshot} from "firebase-admin/firestore";
import {db} from "./firebase";
import {generateSearchTerms} from "./searchTerms";

export type DocumentData = Record<string, unknown>;
export type SearchDocument = QueryDocumentSnapshot<DocumentData>;
export type CollectionType = "user" | "client" | "billing" | "buyOrder" | "catalogArticle";

const BATCH_SIZE = 400;

const stringFields = {
  user: ["name", "lastName", "email", "uid", "appType"],
  client: ["Cliente Id", "Razón Social", "fullName"],
  billing: ["Numero", "Orden", "Tipo Facturacion", "Total", "A cobrar", "Pagado", "Saldo", "Condicion de pago", "Estado", "Cliente Id", "Marca", "Segmento", "Razon Social"],
  buyOrder: ["Pedido Id", "Orden Id", "Cliente Id", "Razón Social", "Fábrica", "Marca", "Tipo", "Facturación", "Comentarios", "Condición de Pago"],
  catalogArticle: ["brand", "factory", "name"]
} as const;

const numberFields = {
  user: [],
  client: [],
  catalogArticle: ["price"],
  billing: ["Fecha", "Fecha recepción", "Fecha Pago", "Dto", "Timestamp"],
  buyOrder: ["Plazo de entrega", "Fecha de carga", "Descuento", "Días Vencimiento", "Timestamp"],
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
  if (collection !== "client" && collection !== "user") {
    for (const key of numberFields[collection]) {
      if (data[key] === null || data[key] === undefined) patch[key] = 0;
    }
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
  if (collection === "client") {
    return generateSearchTerms(
      String(value(data, "fullName", "clientName", "Razón Social") ?? ""),
      String(value(data, "clientId", "Cliente Id") ?? documentId),
      documentId
    );
  }
  if (collection === "billing") {
    return generateSearchTerms(
      String(value(data, "clientName", "Razon Social", "Razón Social") ?? ""),
      String(value(data, "billingNumber", "Numero") ?? ""),
      String(value(data, "orderId", "Orden") ?? ""),
      String(value(data, "id") ?? documentId)
    );
  }
  if (collection === "catalogArticle") {
    return generateSearchTerms(
      String(value(data, "name") ?? ""),
      String(value(data, "brand") ?? ""),
      String(value(data, "factory") ?? ""),
      String(value(data, "variant") ?? ""),
      String(value(data, "id") ?? documentId),
      documentId
    );
  }
  return generateSearchTerms(
    String(value(data, "client", "Razón Social") ?? ""),
    String(value(data, "order", "Orden Id") ?? ""),
    String(value(data, "factory", "Fábrica") ?? ""),
    String(value(data, "id", "Pedido Id") ?? documentId)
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
    if (!arraysEqual(data.searchTerms, searchTerms)) {
      patch.searchTerms = searchTerms;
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
  if (!arraysEqual(data.searchTerms, searchTerms)) {
    patch.searchTerms = searchTerms;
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

export const maintainClients = onDocumentWritten(
  "users/{uid}/clients/{clientId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "client");
  }
);

export const maintainAllBillings = onDocumentWritten(
  "users/{uid}/allBillings/{billingId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "billing");
  }
);

export const maintainAllBuyOrders = onDocumentWritten(
  "users/{uid}/allBuyOrders/{orderId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "buyOrder");
  }
);

export const maintainBuyOrders = onDocumentWritten(
  "users/{uid}/clients/{clientId}/buyOrders/{orderId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "buyOrder");
  }
);

export const maintainCatalogArticles = onDocumentWritten(
  "users/{uid}/catalogArticles/{articleId}",
  async (event) => {
    const after = getAfter(event);
    if (!after) return;
    await maintainDocument(after, "catalogArticle");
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

    const [users, clients, billings, buyOrders, allBuyOrders, catalogArticles] =
      await Promise.all([
        db.collection("users").where("searchTerms", "==", []).get(),
        db.collectionGroup("clients").where("searchTerms", "==", []).get(),
        db.collectionGroup("allBillings").where("searchTerms", "==", []).get(),
        db.collectionGroup("buyOrders").where("searchTerms", "==", []).get(),
        db.collectionGroup("allBuyOrders").where("searchTerms", "==", []).get(),
        db.collectionGroup("catalogArticles").where("searchTerms", "==", []).get(),
      ]);

    const processed = {
      users: await processSnapshots(users.docs, "user"),
      clients: await processSnapshots(clients.docs, "client"),
      allBillings: await processSnapshots(billings.docs, "billing"),
      allBuyOrders: await processSnapshots(allBuyOrders.docs, "buyOrder"),
      buyOrders: await processSnapshots(buyOrders.docs, "buyOrder"),
      catalogArticles:
        await processSnapshots(catalogArticles.docs, "catalogArticle"),
    };
    return {
      processed,
      total: processed.users + processed.clients + processed.allBillings +
        processed.allBuyOrders + processed.buyOrders +
        processed.catalogArticles,
    };
  }
);
