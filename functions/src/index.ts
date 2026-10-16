import {setGlobalOptions} from "firebase-functions";

export {processPaymentReceipt} from "./paymentReceipt";
export {
  maintainUsers,
  maintainClients,
  maintainAllBillings,
  maintainBuyOrders,
  maintainAllBuyOrders,
  maintainCatalogArticles,
  backfillSearchTerms,
  processSnapshots,
} from "./searchMaintenance";
export {validatePaymentWithoutAI} from "./paymentValidation";
export type {
  PaymentValidationInput,
  PaymentValidationResult,
} from "./paymentValidation";

setGlobalOptions({maxInstances: 10});
