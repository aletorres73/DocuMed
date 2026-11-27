package com.example.documed.data.repository.firebase

import com.example.documed.data.remote.dto.PaymentRequestDto
import com.example.documed.data.remote.dto.SubscriptionConfigDto
import com.example.documed.domain.model.PaymentRequest
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.repository.SubscriptionRepository
import com.example.documed.util.AppLogger
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseSubscriptionRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    auth: FirebaseAuth
) : SubscriptionRepository {

    private val _config = MutableStateFlow<SubscriptionConfig?>(null)
    private var configListener: ListenerRegistration? = null

    private val _paymentRequests = MutableStateFlow<List<PaymentRequest>?>(null)
    private var activeUid: String? = null
    private var requestsListener: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clearRequestsCache()
            }
        }
    }

    @Synchronized
    private fun clearRequestsCache() {
        requestsListener?.remove()
        requestsListener = null
        activeUid = null
        _paymentRequests.value = null
    }

    @Synchronized
    private fun ensureConfigListener() {
        if (configListener != null) return

        val docRef = firestore.collection("appConfig")
            .document("documed")
            .collection("subscription_config")
            .document("current")

        configListener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                AppLogger.w("SubscriptionRepo", "Error listening to config at ${docRef.path}: ${error.localizedMessage}")
                if (_config.value == null) {
                    _config.value = SubscriptionConfigDto().toDomain()
                }
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists() && snapshot.data != null) {
                val configDto = SubscriptionConfigDto.fromMap(snapshot.data)
                if (configDto.plans.isNotEmpty()) {
                    AppLogger.i("SubscriptionRepo", "Config loaded successfully from ${docRef.path}")
                    _config.value = configDto.toDomain()
                } else {
                    _config.value = SubscriptionConfigDto().toDomain()
                }
            } else {
                _config.value = SubscriptionConfigDto().toDomain()
            }
        }
    }

    @Synchronized
    private fun ensureRequestsListener(uid: String) {
        if (activeUid == uid && requestsListener != null) return

        requestsListener?.remove()
        activeUid = uid
        _paymentRequests.value = null

        requestsListener = firestore.collection("users")
            .document(uid)
            .collection("paymentRequests")
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (_paymentRequests.value == null) {
                        _paymentRequests.value = emptyList()
                    }
                    return@addSnapshotListener
                }
                val requests = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PaymentRequestDto::class.java)?.toDomain(doc.id)
                } ?: emptyList()
                _paymentRequests.value = requests
            }
    }

    override fun getSubscriptionConfig(): Flow<SubscriptionConfig> {
        ensureConfigListener()
        return _config.filterNotNull()
    }

    override fun getPaymentRequests(uid: String): Flow<List<PaymentRequest>> {
        if (uid.isEmpty()) {
            return flowOf(emptyList())
        }
        ensureRequestsListener(uid)
        return _paymentRequests.filterNotNull()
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

            if (activeUid == uid) {
                val current = _paymentRequests.value?.filterNot { it.requestId == updatedRequest.requestId }
                if (current != null) {
                    _paymentRequests.value = (listOf(updatedRequest) + current).sortedByDescending { it.date }
                }
            }
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deletePaymentRequest(uid: String, requestId: String): Result<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .collection("paymentRequests").document(requestId)
                .delete()
                .await()

            if (activeUid == uid) {
                val current = _paymentRequests.value
                if (current != null) {
                    _paymentRequests.value = current.filterNot { it.requestId == requestId }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun createMercadoPagoCheckout(planTier: String, billingCycle: String): Result<String> {
        return try {
            val result = functions.getHttpsCallable("createMpPreference")
                .call(mapOf("planTier" to planTier, "billingCycle" to billingCycle))
                .await()
            val initPoint = (result.data as? Map<*, *>)?.get("initPoint") as? String
            if (initPoint.isNullOrBlank()) {
                Result.failure(IllegalStateException("Mercado Pago no devolvió un link de pago."))
            } else {
                Result.success(initPoint)
            }
        } catch (e: Exception) {
            AppLogger.w("SubscriptionRepo", "Error creando checkout MP: ${e.localizedMessage}")
            Result.failure(e)
        }
    }
}
