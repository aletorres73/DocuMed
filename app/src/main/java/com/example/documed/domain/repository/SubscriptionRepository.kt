package com.example.documed.domain.repository

import com.example.documed.domain.model.PaymentRequest
import com.example.documed.domain.model.SubscriptionConfig
import kotlinx.coroutines.flow.Flow

interface SubscriptionRepository {
    fun getSubscriptionConfig(): Flow<SubscriptionConfig>
    fun getPaymentRequests(uid: String): Flow<List<PaymentRequest>>
    suspend fun createPaymentRequest(uid: String, paymentRequest: PaymentRequest): Result<String>
}
