package com.example.documed.data.remote.dto

import com.example.documed.domain.model.PaymentMethod
import com.example.documed.domain.model.PaymentRequest
import com.example.documed.domain.model.PaymentRequestStatus

data class PaymentRequestDto(
    val date: Long = System.currentTimeMillis(),
    val amount: Double = 0.0,
    val status: String = "PENDIENTE",
    val transactionRef: String = "",
    val receiptRef: String = "",
    val fileHash: String = "",
    val reason: String = "",
    val paymentId: Long = 0L,
    val planTier: String = "PRO",
    val billingCycle: String = "MONTHLY",
    val method: String = PaymentMethod.TRANSFER
) {
    fun toDomain(id: String): PaymentRequest {
        return PaymentRequest(
            requestId = id,
            date = date,
            amount = amount,
            status = PaymentRequestStatus.fromString(status),
            transactionRef = transactionRef,
            receiptRef = receiptRef,
            fileHash = fileHash,
            reason = reason,
            paymentId = paymentId,
            planTier = planTier,
            billingCycle = billingCycle,
            method = method
        )
    }

    companion object {
        fun fromDomain(paymentRequest: PaymentRequest): PaymentRequestDto {
            return PaymentRequestDto(
                date = paymentRequest.date,
                amount = paymentRequest.amount,
                status = paymentRequest.status.name,
                transactionRef = paymentRequest.transactionRef,
                receiptRef = paymentRequest.receiptRef,
                fileHash = paymentRequest.fileHash,
                reason = paymentRequest.reason,
                paymentId = paymentRequest.paymentId,
                planTier = paymentRequest.planTier,
                billingCycle = paymentRequest.billingCycle,
                method = paymentRequest.method
            )
        }
    }
}
