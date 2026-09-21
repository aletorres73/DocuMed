package com.example.documed.domain.repository

import com.example.documed.domain.model.Evolution
import kotlinx.coroutines.flow.Flow

interface EvolutionRepository {
    fun getEvolutions(tenantId: String, clientId: String): Flow<List<Evolution>>
    suspend fun addEvolution(tenantId: String, clientId: String, evolution: Evolution): Result<String>
}
