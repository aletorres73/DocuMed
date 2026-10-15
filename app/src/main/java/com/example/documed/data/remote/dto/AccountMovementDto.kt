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
    val method: String = "",
    val paidAmount: Double = 0.0,
    val status: String = "PENDING",
    val parentChargeId: String = ""
) {
    fun toDomain(): AccountMovement {
        val movType = if (type.equals("PAYMENT", ignoreCase = true)) MovementType.PAYMENT else MovementType.CHARGE
        val calculatedStatus = if (status.isNotBlank()) status else {
            if (movType == MovementType.PAYMENT) "PAID"
            else if (paidAmount >= amount && amount > 0) "PAID"
            else if (paidAmount > 0) "PARTIAL"
            else "PENDING"
        }

        return AccountMovement(
            movementId = movementId,
            clientId = clientId,
            date = date,
            type = movType,
            amount = amount,
            concept = concept,
            method = method,
            paidAmount = paidAmount,
            status = calculatedStatus,
            parentChargeId = parentChargeId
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
                method = movement.method,
                paidAmount = movement.paidAmount,
                status = movement.calculateStatus(),
                parentChargeId = movement.parentChargeId
            )
        }
    }
}
