package com.example.documed.domain.repository

import com.example.documed.domain.model.EvolutionImage

interface StorageRepository {
    suspend fun uploadEvolutionImage(tenantId: String, clientId: String, imageUriString: String): Result<EvolutionImage>
    suspend fun uploadClientPhoto(tenantId: String, clientId: String, imageUriString: String): Result<String>
    suspend fun uploadPaymentReceipt(uid: String, timestamp: Long, imageUriString: String, mimeType: String): Result<String>
    suspend fun deleteEvolutionImage(imageUrl: String): Result<Unit>
}
