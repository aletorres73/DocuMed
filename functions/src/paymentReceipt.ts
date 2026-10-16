import {onObjectFinalized} from "firebase-functions/v2/storage";
import {defineSecret} from "firebase-functions/params";
import * as admin from "firebase-admin";
import * as crypto from "crypto";
import * as nodemailer from "nodemailer";
import {GoogleGenerativeAI} from "@google/generative-ai";
import {geminiApiKey} from "./firebase";
import {
  validatePaymentWithoutAI,
  type PaymentValidationResult,
} from "./paymentValidation";

const smtpUserSecret = defineSecret("SMTP_USER");
const smtpPassSecret = defineSecret("SMTP_PASS");

interface StorageEvent {
  data: {
    name?: string;
    bucket: string;
    contentType?: string;
    size?: string | number;
  };
}

interface SubscriptionConfig {
  adminEmail?: string;
  smtpHost?: string;
  smtpPort?: number;
  plans?: Record<string, {
    priceArs?: number;
    priceAnnualArs?: number;
  }>;
  paymentInfo?: {
    cbu?: string;
    alias?: string;
  };
}

type AppVariant = "android" | "grocery" | "shoes" | "documed";

interface AIValidationResult {
  valid: boolean;
  amount: number;
  ref: string;
  receiptDate: string;
  reason: string;
}

interface PaymentEntry {
  date: number;
  amount: number;
  status: string;
  transactionRef: string;
  receiptRef: string;
  fileHash?: string;
  reason?: string;
  paymentId?: number;
  planTier?: string;
  billingCycle?: string;
}

/**
 * Recupera la configuración de suscripción y pago desde Firestore.
 */
async function getAppVariant(userId: string): Promise<AppVariant> {
  const userDoc = await admin.firestore().collection("users").doc(userId).get();
  if (!userDoc.exists) {
    throw new Error(`No existe el perfil del usuario ${userId}`);
  }

  const appType = userDoc.data()?.appType;
  if (typeof appType !== "string") {
    throw new Error(`El usuario ${userId} no tiene una variante de app válida`);
  }

  const normalizedAppType = appType.trim().toLowerCase();
  if (normalizedAppType === "android" || normalizedAppType === "grocery" ||
    normalizedAppType === "shoes" || normalizedAppType === "documed") {
    return normalizedAppType;
  }

  throw new Error(`Variante de app no reconocida para el usuario ${userId}`);
}

async function getSubscriptionConfig(
  appVariant: AppVariant
): Promise<SubscriptionConfig> {
  const configRef = admin
    .firestore()
    .collection("appConfig")
    .doc(appVariant)
    .collection("subscription_config")
    .doc("current");
  const configDoc = await configRef.get();

  if (!configDoc.exists) {
    throw new Error("No existe documento de configuración de suscripción");
  }

  return configDoc.data() as SubscriptionConfig;
}

const GEMINI_MODELS = [
  "gemini-2.5-flash-lite",
  "gemini-2.5-flash",
  "gemini-1.5-flash",
];
const MAX_RETRIES_PER_MODEL = 3;

const sleep = (ms: number): Promise<void> =>
  new Promise((resolve) => setTimeout(resolve, ms));

function isTransientGeminiError(error: unknown): boolean {
  const status = (error as {status?: number})?.status;
  return status === 429 || status === 500 || status === 503;
}

async function analyzeReceiptWithGemini(
  base64Image: string,
  mimeType: string,
  targetCbu: string,
  targetAlias: string,
  expectedDate: string,
  apiKey: string
): Promise<AIValidationResult> {
  const genAI = new GoogleGenerativeAI(apiKey);

  const prompt =
    "Analiza este comprobante de transferencia bancaria " +
    "(puede ser una imagen o un PDF).\n" +
    "Reglas de validación (valid = false si alguna falla):\n" +
    `1. El CBU/Alias debe ser: "${targetCbu}" o "${targetAlias}".\n` +
    `2. La fecha debe ser: "${expectedDate}" (margen de ` +
    "1 día por zona horaria).\n\n" +
    "Extrae monto, referencia y fecha legible.\n" +
    "Responde strictly en JSON válido sin markdown:\n" +
    "{\n" +
    "  \"valid\": boolean,\n" +
    "  \"amount\": number,\n" +
    "  \"ref\": string,\n" +
    "  \"receiptDate\": string,\n" +
    "  \"reason\": string\n" +
    "}";

  let lastError: unknown;

  for (const modelName of GEMINI_MODELS) {
    const model = genAI.getGenerativeModel({model: modelName});

    for (let attempt = 0; attempt < MAX_RETRIES_PER_MODEL; attempt++) {
      try {
        const result = await model.generateContent([
          prompt,
          {
            inlineData: {
              data: base64Image,
              mimeType,
            },
          },
        ]);

        const rawText = result.response.text();
        const cleanJsonStr = rawText.replace(/```json|```/g, "").trim();

        return JSON.parse(cleanJsonStr) as AIValidationResult;
      } catch (error) {
        lastError = error;
        if (!isTransientGeminiError(error)) throw error;

        const delayMs = 2000 * Math.pow(2, attempt) +
          Math.floor(Math.random() * 500);
        console.warn(
          `Gemini ${modelName} intento ${attempt + 1}/` +
          `${MAX_RETRIES_PER_MODEL} falló (transitorio). Reintento en ${delayMs}ms.`
        );
        await sleep(delayMs);
      }
    }
    console.warn(`Modelo ${modelName} agotado, probando modelo alternativo...`);
  }

  throw lastError;
}

function getPaymentRequestId(filePath: string): string | null {
  const segments = filePath.split("/");
  if (segments.length !== 3 || segments[0] !== "receipts" || !segments[2]) {
    return null;
  }
  const fileName = segments[2];
  const extensionIndex = fileName.lastIndexOf(".");
  return extensionIndex > 0 ? fileName.slice(0, extensionIndex) : null;
}

async function checkUserDuplicateHash(
  userId: string,
  fileHash: string
): Promise<boolean> {
  const matches = await admin.firestore()
    .collection("users")
    .doc(userId)
    .collection("paymentRequests")
    .where("fileHash", "==", fileHash)
    .limit(1)
    .get();
  return !matches.empty;
}

async function recordRejectedPayment(
  userId: string,
  filePath: string,
  fileHash: string,
  reason: string
): Promise<void> {
  const userRef = admin.firestore().collection("users").doc(userId);
  const requestId = getPaymentRequestId(filePath);
  if (!requestId) {
    console.error(`No se pudo obtener paymentRequestId desde ${filePath}`);
    return;
  }
  const paymentRef = userRef.collection("paymentRequests").doc(requestId);
  const counterRef = admin
    .firestore()
    .collection("appConfig")
    .doc("counters");

  await admin.firestore().runTransaction(async (transaction) => {
    const userDoc = await transaction.get(userRef);
    const counterDoc = await transaction.get(counterRef);
    if (!userDoc.exists) return;
    const paymentDoc = await transaction.get(paymentRef);
    if (!paymentDoc.exists) {
      console.error(`No existe paymentRequest ${paymentRef.path}`);
      return;
    }

    const payment = paymentDoc.data() as PaymentEntry;
    if (payment.status !== "PENDIENTE" || payment.receiptRef !== filePath) return;

    const currentCounter = counterDoc.exists
      ? (counterDoc.data()?.lastPaymentId || 0)
      : 0;
    const paymentId = currentCounter + 1;

    transaction.set(
      counterRef,
      {lastPaymentId: admin.firestore.FieldValue.increment(1)},
      {merge: true}
    );

    transaction.update(paymentRef, {
      status: "RECHAZADO",
      reason,
      fileHash,
      paymentId,
    });

    const usedPaymentRef = userRef.collection("used_payments").doc(`hash_${fileHash}`);
    transaction.set(usedPaymentRef, {
      fileHash,
      filePath,
      status: "RECHAZADO",
      reason,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });
}

async function updateUserSubscription(
  userId: string,
  aiResponse: AIValidationResult,
  filePath: string,
  fileHash: string,
  subscriptionConfig: SubscriptionConfig
): Promise<void> {
  const userRef = admin.firestore().collection("users").doc(userId);
  const requestId = getPaymentRequestId(filePath);
  if (!requestId) {
    console.error(`No se pudo obtener paymentRequestId desde ${filePath}`);
    return;
  }
  const paymentRef = userRef.collection("paymentRequests").doc(requestId);
  const counterRef = admin
    .firestore()
    .collection("appConfig")
    .doc("counters");

  const now = Date.now();
  const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000;

  await admin.firestore().runTransaction(async (transaction) => {
    const userDoc = await transaction.get(userRef);
    const counterDoc = await transaction.get(counterRef);
    const paymentDoc = await transaction.get(paymentRef);

    if (!userDoc.exists) {
      throw new Error(`Usuario ${userId} no existe en Firestore`);
    }
    if (!paymentDoc.exists) {
      console.error(`No existe paymentRequest ${paymentRef.path}; no se aprueba.`);
      return;
    }

    const targetPayment = paymentDoc.data() as PaymentEntry;
    if (targetPayment.status !== "PENDIENTE" || targetPayment.receiptRef !== filePath) return;

    const planTier = targetPayment.planTier || "";
    const planConfig = subscriptionConfig.plans?.[planTier.toLowerCase()];
    const configuredAmount = targetPayment.billingCycle === "ANNUAL" ?
      planConfig?.priceAnnualArs :
      planConfig?.priceArs;
    const submittedAmount = targetPayment.amount || 0;
    const expectedAmount = Number(configuredAmount) || 0;
    const currentExpire = userDoc.data()?.subscriptionExpiresAt || 0;
    let status = "RECHAZADO";
    let reason = "";
    let subscriptionExpiresAt: number | undefined;

    const cleanRef = (aiResponse.ref || "").trim().toLowerCase().replace(/[^a-z0-9]/g, "");
    const transferRef = cleanRef.length > 0 ?
      userRef.collection("used_payments").doc(`ref_${cleanRef}`) :
      null;
    const transferRefDoc = transferRef ? await transaction.get(transferRef) : null;
    if (aiResponse.valid && transferRefDoc?.exists) {
      aiResponse.valid = false;
      aiResponse.reason = `El número de transferencia/comprobante (${aiResponse.ref}) ya fue utilizado en un pago aprobado.`;
    }

    const validPlanTiers = ["BASIC", "PRO", "TEAM"];
    const validBillingCycles = ["MONTHLY", "ANNUAL"];
    if (!Number.isFinite(expectedAmount) || expectedAmount <= 0) {
      reason = "El pago pendiente no tiene un monto esperado válido.";
    } else if (Math.abs(submittedAmount - expectedAmount) > 0.01) {
      reason = "El importe del pago no coincide con el precio vigente del plan.";
    } else if (!validPlanTiers.includes(planTier)) {
      reason = "El pago pendiente no tiene un plan válido asociado.";
    } else if (!validBillingCycles.includes(targetPayment.billingCycle || "")) {
      reason = "El pago pendiente no tiene un ciclo de facturación válido.";
    } else if (!Number.isFinite(aiResponse.amount) || aiResponse.amount <= 0) {
      reason = "No se pudo detectar un monto válido en el comprobante.";
    } else if (aiResponse.valid) {
      const TOLERANCE_ARS = 10;
      if (expectedAmount > 0 && aiResponse.amount < (expectedAmount - TOLERANCE_ARS)) {
        reason = `El monto en el comprobante ($${aiResponse.amount || 0} ARS) es inferior al valor del plan ($${expectedAmount} ARS).`;
      } else {
        status = "APROBADO";
        reason = "Comprobante verificado correctamente. Suscripción activada.";

        const baseDate = Math.max(currentExpire, now);
        const ANNUAL_DAYS_MS = 365 * 24 * 60 * 60 * 1000;
        const durationToAdd = targetPayment.billingCycle === "ANNUAL" ?
          ANNUAL_DAYS_MS :
          THIRTY_DAYS_MS;

        subscriptionExpiresAt = baseDate + durationToAdd;
      }
    } else {
      reason = aiResponse.reason || "El CBU/Alias o la fecha del comprobante no coinciden con los datos oficiales.";
    }

    const currentCounter = counterDoc.exists
      ? (counterDoc.data()?.lastPaymentId || 0)
      : 0;
    const paymentId = currentCounter + 1;

    transaction.set(
      counterRef,
      {lastPaymentId: admin.firestore.FieldValue.increment(1)},
      {merge: true}
    );

    transaction.update(paymentRef, {
      amount: aiResponse.amount || 0,
      transactionRef: aiResponse.ref || "",
      fileHash,
      status,
      reason,
      paymentId,
    });

    if (status === "APROBADO" && subscriptionExpiresAt !== undefined) {
      transaction.update(userRef, {
        subscriptionExpiresAt,
        activePlanTier: targetPayment.planTier,
      });
    }

    const usedPaymentRef = userRef.collection("used_payments").doc(`pay_${paymentId}`);
    transaction.set(usedPaymentRef, {
      paymentId,
      fileHash,
      transactionRef: aiResponse.ref || "",
      status,
      amount: aiResponse.amount || 0,
      reason,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    if (status === "APROBADO" && transferRef) {
      transaction.create(transferRef, {
        transactionRef: aiResponse.ref || "",
        paymentId,
        filePath,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
  });
}

async function recordPaymentFallback(
  userId: string,
  filePath: string,
  fileHash: string,
  validation: PaymentValidationResult
): Promise<void> {
  const userRef = admin.firestore().collection("users").doc(userId);
  const requestId = getPaymentRequestId(filePath);
  if (!requestId) {
    console.error(`No se pudo obtener paymentRequestId desde ${filePath}`);
    return;
  }
  const paymentRef = userRef.collection("paymentRequests").doc(requestId);
  const counterRef = admin
    .firestore()
    .collection("appConfig")
    .doc("counters");

  await admin.firestore().runTransaction(async (transaction) => {
    const userDoc = await transaction.get(userRef);
    const counterDoc = await transaction.get(counterRef);
    const paymentDoc = await transaction.get(paymentRef);

    if (!userDoc.exists) {
      throw new Error(`Usuario ${userId} no existe en Firestore`);
    }

    if (!paymentDoc.exists) {
      console.error(`No existe paymentRequest ${paymentRef.path}; no se aplica fallback.`);
      return;
    }

    const targetPayment = paymentDoc.data() as PaymentEntry;
    if (targetPayment.status !== "PENDIENTE" || targetPayment.receiptRef !== filePath) return;
    const reason = "No pudimos verificar tu comprobante automáticamente. Nuestro equipo lo revisará.";

    const currentCounter = counterDoc.exists
      ? (counterDoc.data()?.lastPaymentId || 0)
      : 0;
    const paymentId = currentCounter + 1;

    transaction.set(
      counterRef,
      {lastPaymentId: admin.firestore.FieldValue.increment(1)},
      {merge: true}
    );

    transaction.update(paymentRef, {
      status: validation.status,
      reason,
      fileHash,
      paymentId,
    });

    const usedPaymentRef = userRef
      .collection("used_payments")
      .doc(`pay_${paymentId}`);
    transaction.set(usedPaymentRef, {
      paymentId,
      fileHash,
      filePath,
      status: validation.status,
      amount: targetPayment.amount,
      reason,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });
}

async function getMailConfig(appVariant: AppVariant): Promise<{
  adminEmail: string;
  smtpHost: string;
  smtpPort: number;
  smtpUser: string;
  smtpPass: string;
}> {
  const data = await getSubscriptionConfig(appVariant);
  return {
    adminEmail: data.adminEmail || process.env.ADMIN_EMAIL || "",
    smtpHost: data.smtpHost || process.env.SMTP_HOST || "smtp.gmail.com",
    smtpPort: data.smtpPort || parseInt(process.env.SMTP_PORT || "587"),
    smtpUser: smtpUserSecret.value(),
    smtpPass: smtpPassSecret.value(),
  };
}

async function sendPendingPaymentAlert(
  userId: string,
  filePath: string,
  reason: string,
  attemptCount: number,
  appVariant: AppVariant
): Promise<void> {
  const mailConfig = await getMailConfig(appVariant);

  if (!mailConfig.adminEmail || !mailConfig.smtpUser) {
    console.warn("Config de correo incompleta, alerta no enviada.");
    return;
  }

  const transporter = nodemailer.createTransport({
    host: mailConfig.smtpHost,
    port: mailConfig.smtpPort,
    secure: mailConfig.smtpPort === 465,
    auth: {
      user: mailConfig.smtpUser,
      pass: mailConfig.smtpPass,
    },
  });

  const subject = `⚠️ Pago Pendiente - Usuario ${userId}`;
  const html = `
    <h2>Alerta de Pago Pendiente (DocuMed)</h2>
    <p><strong>Usuario:</strong> ${userId}</p>
    <p><strong>Archivo:</strong> ${filePath}</p>
    <p><strong>Intentos fallidos:</strong> ${attemptCount}</p>
    <p><strong>Último motivo:</strong> ${reason}</p>
    <p>Este pago requiere revisión manual.</p>
  `;

  await transporter.sendMail({
    from: mailConfig.smtpUser,
    to: mailConfig.adminEmail,
    subject,
    html,
  });

  console.log(`Alerta enviada a ${mailConfig.adminEmail} para usuario ${userId}`);
}

export const processPaymentReceipt = onObjectFinalized(
  {
    secrets: [geminiApiKey, smtpUserSecret, smtpPassSecret],
    memory: "512MiB",
    timeoutSeconds: 180,
  },
  async (event: StorageEvent) => {
    const filePath = event.data?.name;
    let mimeType = event.data?.contentType || "";
    const size = Number(event.data?.size) || 0;

    if (!filePath || !filePath.startsWith("receipts/")) return;

    if (filePath.includes("/shared_documents/")) {
      console.log(`Archivo ignorado: ${filePath}`);
      return;
    }

    if (!mimeType || mimeType === "application/octet-stream") {
      const lowerPath = filePath.toLowerCase();
      if (lowerPath.endsWith(".pdf")) {
        mimeType = "application/pdf";
      } else if (lowerPath.endsWith(".jpg") || lowerPath.endsWith(".jpeg")) {
        mimeType = "image/jpeg";
      } else if (lowerPath.endsWith(".png")) {
        mimeType = "image/png";
      } else if (lowerPath.endsWith(".webp")) {
        mimeType = "image/webp";
      }
    }

    const isSupported =
      mimeType.startsWith("image/") || mimeType === "application/pdf";
    if (!isSupported) {
      console.log(`Archivo ignorado (no soportado): ${filePath}`);
      return;
    }
    if (size === 0) return;

    const pathSegments = filePath.split("/");
    if (pathSegments.length < 3) return;

    const userId = pathSegments[1];
    console.log(`Procesando comprobante para usuario: ${userId}`);

    let appVariant: AppVariant;
    try {
      appVariant = await getAppVariant(userId);
    } catch (error) {
      console.error(`No se pudo resolver la variante para ${userId}:`, error);
      return;
    }

    try {
      const bucket = admin.storage().bucket(event.data.bucket);
      const file = bucket.file(filePath);

      const [buffer] = await file.download();
      const fileHash = crypto.createHash("sha256").update(buffer).digest("hex");

      const isDuplicateHash = await checkUserDuplicateHash(userId, fileHash);
      if (isDuplicateHash) {
        console.log(`Comprobante duplicado por Hash SHA-256 para usuario ${userId}`);
        await recordRejectedPayment(
          userId,
          filePath,
          fileHash,
          "El comprobante subido ya fue registrado anteriormente en tu cuenta."
        );
        return;
      }

      const subscriptionConfig = await getSubscriptionConfig(appVariant);
      const targetCbu = subscriptionConfig.paymentInfo?.cbu || "";
      const targetAlias = subscriptionConfig.paymentInfo?.alias || "";

      const base64Image = buffer.toString("base64");

      const expectedDate = new Date().toLocaleDateString("es-AR", {
        timeZone: "America/Argentina/Buenos_Aires",
      });

      const aiResponse = await analyzeReceiptWithGemini(
        base64Image,
        mimeType,
        targetCbu,
        targetAlias,
        expectedDate,
        geminiApiKey.value()
      );

      console.log("Resultado de Gemini:", aiResponse);

      await updateUserSubscription(
        userId,
        aiResponse,
        filePath,
        fileHash,
        subscriptionConfig
      );
      console.log(`Proceso completado para ${userId}`);
    } catch (error) {
      console.error(`Error procesando recibo para ${userId}:`, error);

      try {
        const file = admin.storage().bucket(event.data.bucket).file(filePath);
        const [buffer] = await file.download();
        const fileHash = crypto.createHash("sha256").update(buffer).digest("hex");

        const validation = validatePaymentWithoutAI({
          mimeType,
          fileSizeBytes: size,
        });
        await recordPaymentFallback(userId, filePath, fileHash, validation);
        try {
          const errorMessage =
            (error as {message?: string})?.message || "Error desconocido";
          await sendPendingPaymentAlert(
            userId,
            filePath,
            errorMessage,
            1,
            appVariant
          );
        } catch (mailError) {
          console.error(`Error enviando alerta para ${userId}:`, mailError);
        }
      } catch (fallbackError) {
        console.error(`Error aplicando fallback para ${userId}:`, fallbackError);
      }
    }
  }
);
