package com.example.documed.domain.repository

import com.example.documed.domain.model.Evolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface EvolutionRepository {
    fun getEvolutions(tenantId: String, clientId: String): Flow<List<Evolution>>
    fun hasMoreEvolutions(tenantId: String, clientId: String): Flow<Boolean> = flowOf(false)
    fun isLoadingMoreEvolutions(tenantId: String, clientId: String): Flow<Boolean> = flowOf(false)
    suspend fun loadMoreEvolutions(tenantId: String, clientId: String): Result<Unit> = Result.success(Unit)
    suspend fun getEvolutionById(tenantId: String, clientId: String, evolutionId: String): Result<Evolution?>
    suspend fun addEvolution(tenantId: String, clientId: String, evolution: Evolution): Result<String>
    suspend fun updateEvolution(tenantId: String, clientId: String, evolution: Evolution): Result<Unit>
    suspend fun deleteEvolution(tenantId: String, clientId: String, evolutionId: String): Result<Unit>
}
