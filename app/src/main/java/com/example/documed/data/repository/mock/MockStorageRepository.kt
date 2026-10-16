package com.example.documed.data.repository.mock

import com.example.documed.domain.model.EvolutionImage
import com.example.documed.domain.repository.StorageRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockStorageRepository @Inject constructor() : StorageRepository {

    override suspend fun uploadEvolutionImage(
        tenantId: String,
        clientId: String,
        imageUriString: String
    ): Result<EvolutionImage> {
        val image = EvolutionImage(
            original = imageUriString,
            thumbnail = imageUriString
        )
        return Result.success(image)
    }

    override suspend fun uploadClientPhoto(
        tenantId: String,
        clientId: String,
        imageUriString: String
    ): Result<String> {
        return Result.success(imageUriString)
    }

    override suspend fun uploadPaymentReceipt(
        uid: String,
        timestamp: Long,
        imageUriString: String,
        mimeType: String
    ): Result<String> {
        return Result.success("receipts/$uid/$timestamp.jpg")
    }

    override suspend fun deleteEvolutionImage(imageUrl: String): Result<Unit> {
        return Result.success(Unit)
    }
}
