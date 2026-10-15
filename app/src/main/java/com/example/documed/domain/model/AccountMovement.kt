package com.example.documed.domain.model

enum class MovementType {
    CHARGE,  // Cargo / Deuda
    PAYMENT  // Pago / Abono
}

data class AccountMovement(
    val movementId: String = "",
    val clientId: String = "",
    val date: Long = System.currentTimeMillis(),
    val type: MovementType = MovementType.CHARGE,
    val amount: Double = 0.0,
    val concept: String = "",
    val method: String = "Efectivo",
    val paidAmount: Double = 0.0,
    val status: String = "PENDING",
    val parentChargeId: String = ""
) {
    fun calculateStatus(): String {
        if (type == MovementType.PAYMENT) return "PAID"
        return when {
            paidAmount >= amount && amount > 0 -> "PAID"
            paidAmount > 0 -> "PARTIAL"
            else -> "PENDING"
        }
    }
}
