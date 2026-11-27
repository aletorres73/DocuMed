package com.example.documed.domain.repository

import com.example.documed.domain.model.PaymentRequest
import com.example.documed.domain.model.SubscriptionConfig
import kotlinx.coroutines.flow.Flow

interface SubscriptionRepository {
    fun getSubscriptionConfig(): Flow<SubscriptionConfig>
    fun getPaymentRequests(uid: String): Flow<List<PaymentRequest>>
    suspend fun createPaymentRequest(uid: String, paymentRequest: PaymentRequest): Result<String>
    suspend fun deletePaymentRequest(uid: String, requestId: String): Result<Unit>

    /** Crea una preferencia de Checkout Pro y devuelve la URL (init_point) a abrir. */
    suspend fun createMercadoPagoCheckout(planTier: String, billingCycle: String): Result<String>
}
