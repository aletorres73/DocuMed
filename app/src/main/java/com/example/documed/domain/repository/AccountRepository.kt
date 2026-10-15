package com.example.documed.domain.repository

import com.example.documed.domain.model.AccountMovement
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun getAccountMovements(tenantId: String, clientId: String): Flow<List<AccountMovement>>
    suspend fun addMovement(tenantId: String, movement: AccountMovement): Result<String>
    suspend fun updateMovement(tenantId: String, movement: AccountMovement): Result<Unit>
    suspend fun deleteMovement(tenantId: String, clientId: String, movementId: String): Result<Unit>
}
