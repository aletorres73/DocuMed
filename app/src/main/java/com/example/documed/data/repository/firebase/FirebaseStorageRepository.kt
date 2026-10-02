package com.example.documed.data.repository.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.documed.domain.model.EvolutionImage
import com.example.documed.domain.repository.StorageRepository
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseStorageRepository @Inject constructor(
    private val firebaseStorage: FirebaseStorage,
    @ApplicationContext private val context: Context
) : StorageRepository {

    private fun compressUriToWebpBytes(uri: Uri, quality: Int = 80): ByteArray? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (bitmap == null) return null

            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, outputStream)
            val bytes = outputStream.toByteArray()
            bitmap.recycle()
            bytes
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    override suspend fun uploadEvolutionImage(
        tenantId: String,
        clientId: String,
        imageUriString: String
    ): Result<EvolutionImage> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(imageUriString)
            val webpBytes = compressUriToWebpBytes(uri)
                ?: return@withContext Result.failure(Exception("No se pudo procesar la imagen"))

            val fileName = "${UUID.randomUUID()}.webp"
            val ref = firebaseStorage.reference
                .child("tenants")
                .child(tenantId)
                .child("clients")
                .child(clientId)
                .child("evolutions")
                .child(fileName)

            val metadata = StorageMetadata.Builder()
                .setContentType("image/webp")
                .build()

            val uploadTask = ref.putBytes(webpBytes, metadata).await()
            val downloadUrl = uploadTask.storage.downloadUrl.await().toString()

            val image = EvolutionImage(
                original = downloadUrl,
                thumbnail = downloadUrl
            )
            Result.success(image)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun uploadClientPhoto(
        tenantId: String,
        clientId: String,
        imageUriString: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(imageUriString)
            val webpBytes = compressUriToWebpBytes(uri)
                ?: return@withContext Result.failure(Exception("No se pudo procesar la imagen"))

            val ref = firebaseStorage.reference
                .child("tenants")
                .child(tenantId)
                .child("clients")
                .child(clientId)
                .child("profile.webp")

            val metadata = StorageMetadata.Builder()
                .setContentType("image/webp")
                .build()

            val uploadTask = ref.putBytes(webpBytes, metadata).await()
            val downloadUrl = uploadTask.storage.downloadUrl.await().toString()

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteEvolutionImage(imageUrl: String): Result<Unit> {
        return try {
            val ref = firebaseStorage.getReferenceFromUrl(imageUrl)
            ref.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
