package com.example.documed.ui.screens.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.Payment
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PaymentViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    val payments: StateFlow<List<Payment>> = flow {
        val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
        emitAll(paymentRepository.getPayments(tenantId))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun addPayment(clientId: String, clientName: String, amount: Double, method: String, concept: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
            val newPayment = Payment(
                clientId = clientId,
                clientName = clientName,
                amount = amount,
                method = method,
                concept = concept
            )
            paymentRepository.addPayment(tenantId, newPayment)
            onDone()
        }
    }
}
