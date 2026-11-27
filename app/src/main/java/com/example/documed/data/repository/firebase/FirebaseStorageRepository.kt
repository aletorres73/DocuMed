package com.example.documed.data.repository.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.documed.domain.model.EvolutionImage
import com.example.documed.domain.repository.StorageRepository
import com.example.documed.util.AppLogger
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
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
        } catch (e: StorageException) {
            Result.failure(mapStorageException(e, "tenants/"))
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
        } catch (e: StorageException) {
            Result.failure(mapStorageException(e, "tenants/"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun uploadPaymentReceipt(
        uid: String,
        timestamp: Long,
        imageUriString: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(imageUriString)
            val isPdf = mimeType.contains("pdf", ignoreCase = true) || imageUriString.endsWith(".pdf", ignoreCase = true)
            val ext = if (isPdf) "pdf" else "jpg"
            val relativePath = "receipts/$uid/$timestamp.$ext"

            val ref = firebaseStorage.reference.child(relativePath)

            val bytes = if (isPdf) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(Exception("No se pudo leer el archivo PDF"))
            } else {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = if (inputStream != null) BitmapFactory.decodeStream(inputStream) else null
                inputStream?.close()

                if (bitmap != null) {
                    val stream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                    val byteArray = stream.toByteArray()
                    bitmap.recycle()
                    byteArray
                } else {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Result.failure(Exception("No se pudo leer la imagen"))
                }
            }

            val contentType = if (isPdf) "application/pdf" else "image/jpeg"
            val metadata = StorageMetadata.Builder()
                .setContentType(contentType)
                .build()

            ref.putBytes(bytes, metadata).await()

            // Retornamos la ruta relativa que espera la Cloud Function
            Result.success(relativePath)
        } catch (e: StorageException) {
            Result.failure(mapStorageException(e, "receipts/"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapStorageException(e: StorageException, pathHint: String): Exception {
        val causeMessage = e.cause?.localizedMessage
        AppLogger.e(
            "StorageRepo",
            "Error en Firebase Storage ($pathHint): http=${e.httpResultCode}, code=${e.errorCode}, msg=${e.localizedMessage}, cause=$causeMessage",
            e
        )
        val message = when {
            e.errorCode == StorageException.ERROR_NOT_AUTHORIZED || e.httpResultCode == 403 ->
                "Error de permisos en Firebase Storage (403) para '$pathHint'. Revisa las Reglas de Seguridad."
            e.httpResultCode == 402 ->
                "Servicio de almacenamiento temporalmente bloqueado (HTTP 402: facturación del proyecto)."
            else -> buildString {
                append("HTTP ${e.httpResultCode}, código ${e.errorCode}")
                val detail = causeMessage ?: e.localizedMessage
                if (!detail.isNullOrBlank()) {
                    append(": ").append(detail)
                }
            }
        }
        return Exception(message, e)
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
