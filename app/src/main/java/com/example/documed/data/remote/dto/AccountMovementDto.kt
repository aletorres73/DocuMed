package com.example.documed.data.remote.dto

import com.example.documed.domain.model.AccountMovement
import com.example.documed.domain.model.MovementType

data class AccountMovementDto(
    val movementId: String = "",
    val clientId: String = "",
    val date: Long = 0L,
    val type: String = "CHARGE",
    val amount: Double = 0.0,
    val concept: String = "",
    val method: String = ""
) {
    fun toDomain(): AccountMovement {
        return AccountMovement(
            movementId = movementId,
            clientId = clientId,
            date = date,
            type = if (type.equals("PAYMENT", ignoreCase = true)) MovementType.PAYMENT else MovementType.CHARGE,
            amount = amount,
            concept = concept,
            method = method
        )
    }

    companion object {
        fun fromDomain(movement: AccountMovement): AccountMovementDto {
            return AccountMovementDto(
                movementId = movement.movementId,
                clientId = movement.clientId,
                date = movement.date,
                type = movement.type.name,
                amount = movement.amount,
                concept = movement.concept,
                method = movement.method
            )
        }
    }
}
