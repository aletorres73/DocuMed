package com.example.documed.ui.screens.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.Appointment
import com.example.documed.domain.repository.AppointmentRepository
import com.example.documed.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppointmentViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val appointmentRepository: AppointmentRepository
) : ViewModel() {

    val appointments: StateFlow<List<Appointment>> = flow {
        val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
        emitAll(appointmentRepository.getAppointments(tenantId))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun saveAppointment(clientId: String, clientName: String, dateTime: Long, notes: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
            val app = Appointment(
                clientId = clientId,
                clientName = clientName,
                dateTime = dateTime,
                notes = notes
            )
            appointmentRepository.saveAppointment(tenantId, app)
            onDone()
        }
    }

    fun updateStatus(appointmentId: String, status: String) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
            appointmentRepository.updateStatus(tenantId, appointmentId, status)
        }
    }
}
