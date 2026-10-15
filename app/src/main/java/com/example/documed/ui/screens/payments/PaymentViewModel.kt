package com.example.documed.ui.screens.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.Payment
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PaymentViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    val payments: StateFlow<List<Payment>> = authRepository.observeCurrentTenant().flatMapLatest { tenant ->
        val tenantId = tenant?.tenantId ?: ""
        if (tenantId.isNotEmpty()) paymentRepository.getPayments(tenantId) else flowOf(emptyList())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val totalToday: StateFlow<Double> = payments.map { list ->
        val calNow = java.util.Calendar.getInstance()
        list.filter { pay ->
            val calPay = java.util.Calendar.getInstance().apply { timeInMillis = pay.date }
            calNow.get(java.util.Calendar.YEAR) == calPay.get(java.util.Calendar.YEAR) &&
            calNow.get(java.util.Calendar.DAY_OF_YEAR) == calPay.get(java.util.Calendar.DAY_OF_YEAR)
        }.sumOf { it.amount }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    val totalThisMonth: StateFlow<Double> = payments.map { list ->
        val calNow = java.util.Calendar.getInstance()
        list.filter { pay ->
            val calPay = java.util.Calendar.getInstance().apply { timeInMillis = pay.date }
            calNow.get(java.util.Calendar.YEAR) == calPay.get(java.util.Calendar.YEAR) &&
            calNow.get(java.util.Calendar.MONTH) == calPay.get(java.util.Calendar.MONTH)
        }.sumOf { it.amount }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    fun addPayment(
        clientId: String,
        clientName: String,
        amount: Double,
        method: String,
        concept: String,
        date: Long = System.currentTimeMillis(),
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
            val newPayment = Payment(
                clientId = clientId,
                clientName = clientName,
                amount = amount,
                method = method,
                concept = concept,
                date = date
            )
            paymentRepository.addPayment(tenantId, newPayment)
            onDone()
        }
    }
}
