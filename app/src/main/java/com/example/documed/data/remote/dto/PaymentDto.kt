package com.example.documed.data.remote.dto

import com.example.documed.domain.model.Payment

data class PaymentDto(
    val paymentId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val date: Long = System.currentTimeMillis(),
    val amount: Double = 0.0,
    val method: String = "Efectivo",
    val concept: String = ""
) {
    fun toDomain(): Payment {
        return Payment(
            paymentId = paymentId,
            clientId = clientId,
            clientName = clientName,
            date = date,
            amount = amount,
            method = method,
            concept = concept
        )
    }

    companion object {
        fun fromDomain(payment: Payment): PaymentDto {
            return PaymentDto(
                paymentId = payment.paymentId,
                clientId = payment.clientId,
                clientName = payment.clientName,
                date = payment.date,
                amount = payment.amount,
                method = payment.method,
                concept = payment.concept
            )
        }
    }
}
