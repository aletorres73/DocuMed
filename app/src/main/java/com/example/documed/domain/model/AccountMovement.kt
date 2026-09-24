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
    val method: String = "Efectivo"
)
