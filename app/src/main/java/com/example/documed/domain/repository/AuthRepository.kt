package com.example.documed.domain.repository

import com.example.documed.domain.model.Tenant
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUserId: String?
    fun observeAuthState(): Flow<Boolean>
    suspend fun getCurrentTenant(): Result<Tenant?>
    suspend fun login(email: String, password: String): Result<Tenant>
    suspend fun register(email: String, password: String, businessName: String, category: String): Result<Tenant>
    suspend fun logout()
}
