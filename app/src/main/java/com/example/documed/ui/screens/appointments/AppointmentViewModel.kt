@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.documed.ui.screens.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.Appointment
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.repository.AppointmentRepository
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.SubscriptionRepository
import com.example.documed.domain.repository.UserRepository
import com.example.documed.domain.service.QuotaCheckResult
import com.example.documed.domain.service.UsageQuotaService
import com.example.documed.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class DayState(
    val date: LocalDate,
    val appointmentCount: Int = 0
)

data class AppointmentUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val weekStart: LocalDate = LocalDate.now().with(DayOfWeek.MONDAY),
    val daysInWeek: List<DayState> = emptyList(),
    val weekRangeText: String = "",
    val filteredAppointments: List<Appointment> = emptyList(),
    val allAppointments: List<Appointment> = emptyList()
)

@HiltViewModel
class AppointmentViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val appointmentRepository: AppointmentRepository,
    private val usageQuotaService: UsageQuotaService
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val weekStart = MutableStateFlow(LocalDate.now().with(DayOfWeek.MONDAY))

    private val _quotaError = MutableStateFlow<QuotaCheckResult.LimitReached?>(null)
    val quotaError: StateFlow<QuotaCheckResult.LimitReached?> = _quotaError.asStateFlow()

    private val rawAppointments: Flow<List<Appointment>> = authRepository.observeCurrentTenant().flatMapLatest { tenant ->
        val tenantId = tenant?.tenantId ?: ""
        if (tenantId.isNotEmpty()) appointmentRepository.getAppointments(tenantId) else flowOf(emptyList())
    }

    val appointments: StateFlow<List<Appointment>> = rawAppointments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val uiState: StateFlow<AppointmentUiState> = combine(
        rawAppointments,
        selectedDate,
        weekStart
    ) { apps, selDate, wStart ->
        val rangeFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale("es"))
        val startText = wStart.format(rangeFormatter)
        val endText = wStart.plusDays(6).format(rangeFormatter)
        val rangeText = "$startText - $endText"

        val days = (0..6).map { dayOffset ->
            val d = wStart.plusDays(dayOffset.toLong())
            val count = apps.count { app ->
                Instant.ofEpochMilli(app.dateTime).atZone(ZoneId.systemDefault()).toLocalDate() == d
            }
            DayState(date = d, appointmentCount = count)
        }

        val filtered = apps.filter { app ->
            Instant.ofEpochMilli(app.dateTime).atZone(ZoneId.systemDefault()).toLocalDate() == selDate
        }.sortedBy { it.dateTime }

        AppointmentUiState(
            selectedDate = selDate,
            weekStart = wStart,
            daysInWeek = days,
            weekRangeText = rangeText,
            filteredAppointments = filtered,
            allAppointments = apps
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppointmentUiState()
    )

    fun onDateSelected(date: LocalDate) {
        selectedDate.value = date
        val monday = date.with(DayOfWeek.MONDAY)
        if (monday != weekStart.value) {
            weekStart.value = monday
        }
    }

    fun previousWeek() {
        val prev = weekStart.value.minusWeeks(1)
        weekStart.value = prev
        selectedDate.value = prev
    }

    fun nextWeek() {
        val next = weekStart.value.plusWeeks(1)
        weekStart.value = next
        selectedDate.value = next
    }

    fun goToToday() {
        val today = LocalDate.now()
        selectedDate.value = today
        weekStart.value = today.with(DayOfWeek.MONDAY)
    }

    fun clearQuotaError() {
        _quotaError.value = null
    }

    fun saveAppointment(clientId: String, clientName: String, dateTime: Long, notes: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch

            // Validar cuota antes de agendar
            val uid = authRepository.currentUserId ?: ""
            val user = userRepository.getUserProfile(uid).getOrNull()
            val config = subscriptionRepository.getSubscriptionConfig().firstOrNull() ?: SubscriptionConfig()

            val check = usageQuotaService.checkCanAddAppointment(tenantId, user, config)
            if (check is QuotaCheckResult.LimitReached) {
                AppLogger.w("AppointmentViewModel", "Límite de cuota alcanzado para programar turno: ${check.current}/${check.limit}")
                _quotaError.value = check
                return@launch
            }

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
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
            appointmentRepository.updateStatus(tenantId, appointmentId, status)
        }
    }

    fun deleteAppointment(appointmentId: String) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
            appointmentRepository.deleteAppointment(tenantId, appointmentId)
        }
    }
}
