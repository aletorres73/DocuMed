package com.example.documed.ui.screens.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.AccountMovement
import com.example.documed.domain.model.MovementType
import com.example.documed.domain.model.Payment
import com.example.documed.domain.repository.AccountRepository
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
    private val paymentRepository: PaymentRepository,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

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

    fun addServiceOrPayment(
        clientId: String,
        clientName: String,
        totalServiceAmount: Double,
        paidAmount: Double,
        method: String,
        concept: String,
        chargeId: String = "",
        date: Long = System.currentTimeMillis(),
        onDone: () -> Unit
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch

                var effectiveChargeId = chargeId

                // 1. Si se especificó un monto total de servicio (> 0), registrar el movimiento de CARGO
                if (clientId.isNotEmpty() && totalServiceAmount > 0) {
                    val chargeMovement = AccountMovement(
                        clientId = clientId,
                        date = date,
                        type = MovementType.CHARGE,
                        amount = totalServiceAmount,
                        concept = concept,
                        method = "-"
                    )
                    val res = accountRepository.addMovement(tenantId, chargeMovement)
                    if (res.isSuccess) {
                        effectiveChargeId = res.getOrDefault("")
                    }
                }

                // 2. Si se realizó un abono/pago (> 0), registrar el movimiento de PAGO y la entrada en caja
                if (paidAmount > 0) {
                    val paymentConcept = if (totalServiceAmount > 0) "Abono a $concept" else concept
                    if (clientId.isNotEmpty()) {
                        val paymentMovement = AccountMovement(
                            clientId = clientId,
                            date = date + 10L,
                            type = MovementType.PAYMENT,
                            amount = paidAmount,
                            concept = paymentConcept,
                            method = method,
                            parentChargeId = effectiveChargeId
                        )
                        accountRepository.addMovement(tenantId, paymentMovement)
                    }

                    val globalPayment = Payment(
                        clientId = clientId,
                        clientName = clientName,
                        date = date,
                        amount = paidAmount,
                        method = method,
                        concept = paymentConcept
                    )
                    paymentRepository.addPayment(tenantId, globalPayment)
                }

                onDone()
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updatePayment(payment: Payment, oldPayment: Payment, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch

                // 1. Actualizar el pago global
                paymentRepository.updatePayment(tenantId, payment)

                // 2. Si el pago tiene un cliente asociado, sincronizar el movimiento de cuenta corriente
                if (payment.clientId.isNotEmpty()) {
                    val movements = accountRepository.getAccountMovements(tenantId, payment.clientId).firstOrNull() ?: emptyList()
                    val matchingMov = movements.find {
                        it.type == MovementType.PAYMENT &&
                        it.amount == oldPayment.amount &&
                        it.concept == oldPayment.concept &&
                        Math.abs(it.date - oldPayment.date) < 10000
                    } ?: movements.find { it.type == MovementType.PAYMENT && it.amount == oldPayment.amount }

                    if (matchingMov != null) {
                        val updatedMov = matchingMov.copy(
                            amount = payment.amount,
                            concept = payment.concept,
                            method = payment.method,
                            date = payment.date
                        )
                        accountRepository.updateMovement(tenantId, updatedMov)
                    }
                }

                onDone()
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deletePayment(payment: Payment, onDone: () -> Unit = {}) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            try {
                val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch

                // 1. Eliminar de la caja global
                paymentRepository.deletePayment(tenantId, payment.paymentId)

                // 2. Si tiene cliente asociado, eliminar el movimiento correspondiente y recalcular saldo
                if (payment.clientId.isNotEmpty()) {
                    val movements = accountRepository.getAccountMovements(tenantId, payment.clientId).firstOrNull() ?: emptyList()
                    val matchingMov = movements.find {
                        it.type == MovementType.PAYMENT &&
                        it.amount == payment.amount &&
                        it.concept == payment.concept &&
                        Math.abs(it.date - payment.date) < 10000
                    } ?: movements.find { it.type == MovementType.PAYMENT && it.amount == payment.amount }

                    if (matchingMov != null) {
                        accountRepository.deleteMovement(tenantId, payment.clientId, matchingMov.movementId)
                    }
                }

                onDone()
            } finally {
                _isSaving.value = false
            }
        }
    }
}
