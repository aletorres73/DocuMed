package com.example.documed.domain.model

enum class PaymentRequestStatus {
    PENDIENTE,
    APROBADO,
    PENDIENTE_REVISION,
    RECHAZADO;

    companion object {
        fun fromString(status: String): PaymentRequestStatus {
            return entries.find { it.name.equals(status, ignoreCase = true) } ?: PENDIENTE
        }
    }
}

data class PaymentRequest(
    val requestId: String = "",
    val date: Long = System.currentTimeMillis(),
    val amount: Double = 0.0,
    val status: PaymentRequestStatus = PaymentRequestStatus.PENDIENTE,
    val transactionRef: String = "",
    val receiptRef: String = "",
    val fileHash: String = "",
    val reason: String = "",
    val paymentId: Long = 0L,
    val planTier: String = "PRO",
    val billingCycle: String = "MONTHLY",
    val method: String = PaymentMethod.TRANSFER
)

object PaymentMethod {
    const val TRANSFER = "TRANSFER"
    const val MERCADOPAGO = "MERCADOPAGO"
}
