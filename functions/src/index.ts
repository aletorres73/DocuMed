import {setGlobalOptions} from "firebase-functions";

export {processPaymentReceipt} from "./paymentReceipt";
export {
  maintainUsers,
  maintainTenants,
  maintainClients,
  maintainAppointments,
  maintainPayments,
  backfillSearchTerms,
  processSnapshots,
} from "./searchMaintenance";
export {validatePaymentWithoutAI} from "./paymentValidation";
export type {
  PaymentValidationInput,
  PaymentValidationResult,
} from "./paymentValidation";

setGlobalOptions({maxInstances: 10});
