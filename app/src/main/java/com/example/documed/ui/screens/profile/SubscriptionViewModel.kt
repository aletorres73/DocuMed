package com.example.documed.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.*
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.StorageRepository
import com.example.documed.domain.repository.SubscriptionRepository
import com.example.documed.domain.repository.UserRepository
import com.example.documed.domain.service.PlanUsageStats
import com.example.documed.domain.service.UsageQuotaService
import com.example.documed.util.AnalyticsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val storageRepository: StorageRepository,
    private val usageQuotaService: UsageQuotaService,
    private val analyticsService: AnalyticsService
) : ViewModel() {

    val currentUserProfile: StateFlow<User?> = authRepository.observeCurrentTenant()
        .flatMapLatest { tenant ->
            val uid = tenant?.ownerId ?: authRepository.currentUserId
            if (uid.isNullOrEmpty()) flowOf(null) else userRepository.observeUserProfile(uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val subscriptionConfig: StateFlow<SubscriptionConfig> = subscriptionRepository.getSubscriptionConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SubscriptionConfig()
        )

    val paymentRequests: StateFlow<List<PaymentRequest>> = currentUserProfile
        .flatMapLatest { user ->
            if (user == null || user.uid.isEmpty()) flowOf(emptyList())
            else subscriptionRepository.getPaymentRequests(user.uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeTier: StateFlow<String> = currentUserProfile.map { user ->
        usageQuotaService.resolvePlanTier(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "EXPIRED")

    val daysRemaining: StateFlow<Long> = currentUserProfile.map { user ->
        usageQuotaService.getDaysRemaining(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val usageStats: StateFlow<PlanUsageStats?> = combine(
        authRepository.observeCurrentTenant(),
        currentUserProfile,
        subscriptionConfig
    ) { tenant, user, config ->
        Triple(tenant?.tenantId ?: "", user, config)
    }.map { (tenantId, user, config) ->
        usageQuotaService.getUsageStats(tenantId, user, config)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _uploadMessage = MutableStateFlow<String?>(null)
    val uploadMessage: StateFlow<String?> = _uploadMessage.asStateFlow()

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

    fun submitPaymentReceipt(
        imageUriString: String,
        mimeType: String,
        planTier: String,
        billingCycle: String,
        amount: Double
    ) {
        val uid = authRepository.currentUserId ?: run {
            _uploadError.value = "Debes estar autenticado para enviar un comprobante."
            return
        }

        if (imageUriString.isBlank()) {
            _uploadError.value = "Selecciona la imagen o archivo del comprobante."
            return
        }

        viewModelScope.launch {
            _isUploading.value = true
            _uploadError.value = null
            _uploadMessage.value = null

            val timestamp = System.currentTimeMillis()
            val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
                imageUriString.endsWith(".pdf", ignoreCase = true)
            val ext = if (isPdf) "pdf" else "jpg"
            val expectedPath = "receipts/$uid/$timestamp.$ext"

            val request = PaymentRequest(
                requestId = timestamp.toString(),
                date = timestamp,
                amount = amount,
                status = PaymentRequestStatus.PENDIENTE,
                receiptRef = expectedPath,
                planTier = planTier,
                billingCycle = billingCycle
            )

            // 1. Registrar primero la solicitud en Firestore para evitar condición de carrera con onObjectFinalized
            val createResult = subscriptionRepository.createPaymentRequest(uid, request)
            createResult.onFailure { e ->
                _isUploading.value = false
                _uploadError.value = "Error registrando solicitud: ${e.localizedMessage}"
                return@launch
            }

            // 2. Subir comprobante a Storage
            val uploadResult = storageRepository.uploadPaymentReceipt(
                uid = uid,
                timestamp = timestamp,
                imageUriString = imageUriString,
                mimeType = mimeType
            )

            uploadResult.onSuccess {
                _isUploading.value = false
                _uploadMessage.value = "Comprobante enviado correctamente. Tu pago está en proceso de verificación."
                analyticsService.logEvent("payment_receipt_submitted", mapOf("tier" to planTier, "cycle" to billingCycle))
            }.onFailure { e ->
                subscriptionRepository.deletePaymentRequest(uid, request.requestId)
                _isUploading.value = false
                _uploadError.value = "Error subiendo comprobante: ${e.localizedMessage}"
            }
        }
    }

    fun clearMessages() {
        _uploadMessage.value = null
        _uploadError.value = null
    }

    private val _isCreatingCheckout = MutableStateFlow(false)
    val isCreatingCheckout: StateFlow<Boolean> = _isCreatingCheckout.asStateFlow()

    /** URL de Checkout Pro a abrir (un solo consumo). */
    private val _checkoutUrl = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val checkoutUrl: SharedFlow<String> = _checkoutUrl.asSharedFlow()

    private var awaitingMercadoPagoReturn = false

    fun startMercadoPagoCheckout(planTier: String, billingCycle: String) {
        if (_isCreatingCheckout.value) return
        viewModelScope.launch {
            _isCreatingCheckout.value = true
            _uploadError.value = null
            subscriptionRepository.createMercadoPagoCheckout(planTier, billingCycle)
                .onSuccess { url ->
                    awaitingMercadoPagoReturn = true
                    _checkoutUrl.emit(url)
                    analyticsService.logEvent("mp_checkout_started", mapOf("tier" to planTier, "cycle" to billingCycle))
                }
                .onFailure { e ->
                    _uploadError.value = "No se pudo iniciar el pago con Mercado Pago: ${e.localizedMessage}"
                }
            _isCreatingCheckout.value = false
        }
    }

    /** Llamar cuando la pantalla vuelve a primer plano tras el Checkout. */
    fun onReturnedFromCheckout() {
        if (!awaitingMercadoPagoReturn) return
        awaitingMercadoPagoReturn = false
        _uploadMessage.value = "Si completaste el pago, tu plan se activará automáticamente en unos segundos."
    }
}
