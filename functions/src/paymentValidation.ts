export interface PaymentValidationInput {
  mimeType?: string;
  fileSizeBytes?: number;
  mode?: string;
}

export interface PaymentValidationResult {
  status: "RECHAZADO" | "PENDIENTE_REVISION";
  valid: boolean;
  reason: string;
}

/**
 * Valida un comprobante sin usar IA.
 *
 * @param {PaymentValidationInput} input Información requerida para validar el pago.
 * @return {PaymentValidationResult} Resultado de validación con status, validez y motivo.
 */
export function validatePaymentWithoutAI(
  input: PaymentValidationInput
): PaymentValidationResult {
  const mimeType = input.mimeType || "";
  const fileSizeBytes = input.fileSizeBytes ?? 0;
  const mode = (
    input.mode ||
    process.env.PAYMENT_VALIDATION_MODE ||
    "manual-review"
  ).toLowerCase();

  const isSupported =
    mimeType.startsWith("image/") || mimeType === "application/pdf";
  if (!isSupported) {
    return {
      status: "RECHAZADO",
      valid: false,
      reason: "El archivo subido no es una imagen ni un PDF válido.",
    };
  }
  if (fileSizeBytes < 10240) {
    return {
      status: "RECHAZADO",
      valid: false,
      reason: "El archivo es demasiado pequeño o está vacío.",
    };
  }
  if (mode === "rules-only") {
    return {
      status: "PENDIENTE_REVISION",
      valid: false,
      reason: "No se pudo validar automáticamente sin IA. Se requiere revisión manual.",
    };
  }
  return {
    status: "PENDIENTE_REVISION",
    valid: false,
    reason: "Se activó la revisión manual porque la validación automática sin IA no puede confirmar el pago.",
  };
}
