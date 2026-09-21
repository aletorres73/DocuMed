package com.example.documed.domain.repository

import com.example.documed.domain.model.Payment
import kotlinx.coroutines.flow.Flow

interface PaymentRepository {
    fun getPayments(tenantId: String): Flow<List<Payment>>
    suspend fun addPayment(tenantId: String, payment: Payment): Result<String>
}
