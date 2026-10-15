package com.example.documed.ui.screens.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.AccountMovement
import com.example.documed.domain.model.Client
import com.example.documed.domain.model.MovementType
import com.example.documed.domain.model.Payment
import com.example.documed.domain.repository.AccountRepository
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.ClientRepository
import com.example.documed.domain.repository.PaymentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccountLedgerUiState(
    val client: Client? = null,
    val movements: List<AccountMovement> = emptyList(),
    val totalCharged: Double = 0.0,
    val totalPaid: Double = 0.0,
    val currentBalance: Double = 0.0,
    val isLoading: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val clientRepository: ClientRepository,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    private val currentClientId = MutableStateFlow("")
    private val _tenantId = MutableStateFlow("")

    init {
        viewModelScope.launch {
            authRepository.observeCurrentTenant().collect { tenant ->
                if (tenant != null) {
                    _tenantId.value = tenant.tenantId
                }
            }
        }
    }

    private fun processMovementsWithAllocation(movements: List<AccountMovement>): List<AccountMovement> {
        val payments = movements.filter { it.type == MovementType.PAYMENT }
        val charges = movements.filter { it.type == MovementType.CHARGE }

        // Map payments by parentChargeId
        val explicitPaymentsMap = payments.filter { it.parentChargeId.isNotBlank() }
            .groupBy { it.parentChargeId }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        // Unlinked payments fallback to FIFO allocation
        val unlinkedPayments = payments.filter { pay ->
            pay.parentChargeId.isBlank() || charges.none { it.movementId == pay.parentChargeId }
        }
        var unlinkedAvailable = unlinkedPayments.sumOf { it.amount }

        val sortedCharges = charges.sortedBy { it.date }
        val finalPaidMap = mutableMapOf<String, Double>()

        for (charge in sortedCharges) {
            val explicitPaid = explicitPaymentsMap[charge.movementId] ?: 0.0
            val remainingChargeAmount = (charge.amount - explicitPaid).coerceAtLeast(0.0)

            val fifoAllocated = minOf(unlinkedAvailable, remainingChargeAmount)
            unlinkedAvailable = maxOf(0.0, unlinkedAvailable - fifoAllocated)

            val totalPaidForCharge = explicitPaid + fifoAllocated
            finalPaidMap[charge.movementId] = totalPaidForCharge
        }

        return movements.map { mov ->
            if (mov.type == MovementType.CHARGE) {
                val paid = finalPaidMap[mov.movementId] ?: 0.0
                val status = if (paid >= mov.amount && mov.amount > 0) "PAID" else if (paid > 0) "PARTIAL" else "PENDING"
                mov.copy(
                    paidAmount = paid,
                    status = status
                )
            } else {
                mov.copy(status = "PAID")
            }
        }
    }

    val uiState: StateFlow<AccountLedgerUiState> = combine(
        _tenantId,
        currentClientId
    ) { tid, cid ->
        Pair(tid, cid)
    }.flatMapLatest { (tid, cid) ->
        if (cid.isEmpty()) {
            flowOf(AccountLedgerUiState())
        } else {
            combine(
                clientRepository.getClients(tid),
                accountRepository.getAccountMovements(tid, cid)
            ) { clients, movements ->
                val processedMovements = processMovementsWithAllocation(movements)
                val client = clients.find { it.clientId == cid }
                val totalCharged = processedMovements.filter { it.type == MovementType.CHARGE }.sumOf { it.amount }
                val totalPaid = processedMovements.filter { it.type == MovementType.PAYMENT }.sumOf { it.amount }
                val calculatedBalance = totalCharged - totalPaid

                AccountLedgerUiState(
                    client = client?.copy(balance = calculatedBalance),
                    movements = processedMovements,
                    totalCharged = totalCharged,
                    totalPaid = totalPaid,
                    currentBalance = calculatedBalance,
                    isLoading = false
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AccountLedgerUiState(isLoading = true)
    )

    fun loadClientAccount(clientId: String) {
        currentClientId.value = clientId
    }

    fun addServiceMovement(
        amount: Double,
        concept: String,
        status: String,
        paidAmount: Double,
        paymentMethod: String,
        onDone: () -> Unit
    ) {
        val cid = currentClientId.value
        val tid = _tenantId.value
        val clientName = uiState.value.client?.fullName ?: "Cliente"
        if (cid.isEmpty() || amount <= 0) return

        viewModelScope.launch {
            // 1. Crear el cargo/servicio
            val chargeMovement = AccountMovement(
                clientId = cid,
                date = System.currentTimeMillis(),
                type = MovementType.CHARGE,
                amount = amount,
                concept = concept,
                method = "-"
            )
            val res = accountRepository.addMovement(tid, chargeMovement)
            val createdChargeId = res.getOrDefault("")

            // 2. Si se realizó un abono (Parcial o Pagado), registrar el pago correspondiente vinculado por ID
            val actualPaidAmount = when (status) {
                "PAID" -> amount
                "PARTIAL" -> paidAmount.coerceAtMost(amount)
                else -> 0.0
            }

            if (actualPaidAmount > 0) {
                val paymentConcept = "Abono a $concept"
                val paymentMovement = AccountMovement(
                    clientId = cid,
                    date = System.currentTimeMillis() + 10L,
                    type = MovementType.PAYMENT,
                    amount = actualPaidAmount,
                    concept = paymentConcept,
                    method = paymentMethod,
                    parentChargeId = createdChargeId
                )
                accountRepository.addMovement(tid, paymentMovement)

                // Registrar en la caja global
                val globalPayment = Payment(
                    clientId = cid,
                    clientName = clientName,
                    date = System.currentTimeMillis(),
                    amount = actualPaidAmount,
                    method = paymentMethod,
                    concept = paymentConcept
                )
                paymentRepository.addPayment(tid, globalPayment)
            }

            onDone()
        }
    }

    fun updateMovement(movement: AccountMovement, onDone: () -> Unit = {}) {
        val tid = _tenantId.value
        if (movement.clientId.isEmpty() || movement.movementId.isEmpty() || movement.amount <= 0) return

        viewModelScope.launch {
            accountRepository.updateMovement(tid, movement)
            onDone()
        }
    }

    fun deleteMovement(movement: AccountMovement, onDone: () -> Unit = {}) {
        val tid = _tenantId.value
        if (movement.clientId.isEmpty() || movement.movementId.isEmpty()) return

        viewModelScope.launch {
            accountRepository.deleteMovement(tid, movement.clientId, movement.movementId)
            onDone()
        }
    }
}
