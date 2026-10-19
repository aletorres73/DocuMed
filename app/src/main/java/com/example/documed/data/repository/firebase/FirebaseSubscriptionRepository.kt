package com.example.documed.data.repository.firebase

import com.example.documed.data.remote.dto.PaymentRequestDto
import com.example.documed.data.remote.dto.SubscriptionConfigDto
import com.example.documed.domain.model.PaymentRequest
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.repository.SubscriptionRepository
import com.example.documed.util.AppLogger
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseSubscriptionRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : SubscriptionRepository {

    override fun getSubscriptionConfig(): Flow<SubscriptionConfig> = callbackFlow {
        val docRef = firestore.collection("appConfig")
            .document("android")
            .collection("subscription_config")
            .document("current")

        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                AppLogger.w("SubscriptionRepo", "Error listening to config at ${docRef.path}: ${error.localizedMessage}")
                trySend(SubscriptionConfigDto().toDomain())
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists() && snapshot.data != null) {
                val configDto = SubscriptionConfigDto.fromMap(snapshot.data)
                if (configDto.plans.isNotEmpty()) {
                    AppLogger.i("SubscriptionRepo", "Config loaded successfully from ${docRef.path}")
                    trySend(configDto.toDomain())
                } else {
                    trySend(SubscriptionConfigDto().toDomain())
                }
            } else {
                trySend(SubscriptionConfigDto().toDomain())
            }
        }

        awaitClose { registration.remove() }
    }

    override fun getPaymentRequests(uid: String): Flow<List<PaymentRequest>> = callbackFlow {
        if (uid.isEmpty()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val registration = firestore.collection("users")
            .document(uid)
            .collection("paymentRequests")
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // En caso de error de conexión o permisos, emitir lista vacía para evitar crash en el Flow
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val requests = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PaymentRequestDto::class.java)?.toDomain(doc.id)
                } ?: emptyList()
                trySend(requests)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun createPaymentRequest(uid: String, paymentRequest: PaymentRequest): Result<String> {
        return try {
            val docRef = if (paymentRequest.requestId.isNotBlank()) {
                firestore.collection("users").document(uid)
                    .collection("paymentRequests").document(paymentRequest.requestId)
            } else {
                firestore.collection("users").document(uid)
                    .collection("paymentRequests").document(paymentRequest.date.toString())
            }

            val updatedRequest = paymentRequest.copy(requestId = docRef.id)
            docRef.set(PaymentRequestDto.fromDomain(updatedRequest)).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
