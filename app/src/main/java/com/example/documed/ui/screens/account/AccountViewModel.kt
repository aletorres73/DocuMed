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
                val client = clients.find { it.clientId == cid }
                val totalCharged = movements.filter { it.type == MovementType.CHARGE }.sumOf { it.amount }
                val totalPaid = movements.filter { it.type == MovementType.PAYMENT }.sumOf { it.amount }
                val calculatedBalance = (totalCharged - totalPaid).coerceAtLeast(0.0)

                AccountLedgerUiState(
                    client = client?.copy(balance = calculatedBalance),
                    movements = movements,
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

    fun addCharge(amount: Double, concept: String, onDone: () -> Unit) {
        val cid = currentClientId.value
        val tid = _tenantId.value
        if (cid.isEmpty() || amount <= 0) return

        viewModelScope.launch {
            val movement = AccountMovement(
                clientId = cid,
                date = System.currentTimeMillis(),
                type = MovementType.CHARGE,
                amount = amount,
                concept = concept,
                method = "-"
            )
            accountRepository.addMovement(tid, movement)
            onDone()
        }
    }

    fun addPayment(amount: Double, concept: String, method: String, onDone: () -> Unit) {
        val cid = currentClientId.value
        val tid = _tenantId.value
        val clientName = uiState.value.client?.fullName ?: "Cliente"
        if (cid.isEmpty() || amount <= 0) return

        viewModelScope.launch {
            val movement = AccountMovement(
                clientId = cid,
                date = System.currentTimeMillis(),
                type = MovementType.PAYMENT,
                amount = amount,
                concept = concept,
                method = method
            )
            accountRepository.addMovement(tid, movement)

            // Registrar también en la lista global de cobros
            val payment = Payment(
                clientId = cid,
                clientName = clientName,
                date = System.currentTimeMillis(),
                amount = amount,
                method = method,
                concept = concept
            )
            paymentRepository.addPayment(tid, payment)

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
