package com.example.documed.domain.repository

import com.example.documed.domain.model.Client
import kotlinx.coroutines.flow.Flow

interface ClientRepository {
    fun getClients(tenantId: String): Flow<List<Client>>
    suspend fun getClientById(tenantId: String, clientId: String): Result<Client?>
    suspend fun saveClient(tenantId: String, client: Client): Result<String>
    suspend fun deleteClient(tenantId: String, clientId: String): Result<Unit>
}
