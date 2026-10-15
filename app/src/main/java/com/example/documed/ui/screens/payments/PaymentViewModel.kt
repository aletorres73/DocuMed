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

            // 1. Registrar el movimiento en la cuenta corriente del cliente y actualizar su saldo
            if (clientId.isNotEmpty()) {
                val movement = AccountMovement(
                    clientId = clientId,
                    date = date,
                    type = MovementType.PAYMENT,
                    amount = amount,
                    concept = concept,
                    method = method
                )
                accountRepository.addMovement(tenantId, movement)
            }

            // 2. Registrar el pago en la caja global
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

    fun updatePayment(payment: Payment, oldPayment: Payment, onDone: () -> Unit = {}) {
        viewModelScope.launch {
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
        }
    }

    fun deletePayment(payment: Payment, onDone: () -> Unit = {}) {
        viewModelScope.launch {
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
        }
    }
}
