@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.documed.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.domain.model.*
import com.example.documed.domain.repository.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class DashboardUiState(
    val tenant: Tenant? = null,
    val dictionary: TermDictionary = TermDictionary("Cliente", "Clientes", "Ficha", "Motivo", "Nuevo Cliente"),
    val totalClients: Int = 0,
    val todayAppointmentsCount: Int = 0,
    val totalPendingBalance: Double = 0.0,
    val totalRevenueMonth: Double = 0.0,
    val recentAppointments: List<Appointment> = emptyList(),
    val clientsWithAlerts: List<Client> = emptyList()
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val clientRepository: ClientRepository,
    private val appointmentRepository: AppointmentRepository,
    private val paymentRepository: PaymentRepository,
    private val dictionaryProvider: TermDictionaryProvider
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = authRepository.observeCurrentTenant().flatMapLatest { currentTenant ->
        val tenant = currentTenant ?: return@flatMapLatest flowOf(DashboardUiState())
        val dictionary = dictionaryProvider.getDictionary(tenant.businessCategory)

        combine(
            clientRepository.getClients(tenant.tenantId),
            appointmentRepository.getAppointments(tenant.tenantId),
            paymentRepository.getPayments(tenant.tenantId)
        ) { clients, appointments, payments ->
            val pendingBalance = clients.filter { it.balance > 0 }.sumOf { it.balance }
            val monthlyRevenue = payments.sumOf { it.amount }
            val scheduledAppointments = appointments.filter { it.status == "scheduled" }.sortedBy { it.dateTime }
            val alertClients = clients.filter { it.alerts.isNotEmpty() }

            DashboardUiState(
                tenant = tenant,
                dictionary = dictionary,
                totalClients = clients.size,
                todayAppointmentsCount = scheduledAppointments.size,
                totalPendingBalance = pendingBalance,
                totalRevenueMonth = monthlyRevenue,
                recentAppointments = scheduledAppointments.take(5),
                clientsWithAlerts = alertClients
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )
}
