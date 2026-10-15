package com.example.documed.domain.repository

import com.example.documed.domain.model.Appointment
import kotlinx.coroutines.flow.Flow

interface AppointmentRepository {
    fun getAppointments(tenantId: String): Flow<List<Appointment>>
    suspend fun saveAppointment(tenantId: String, appointment: Appointment): Result<String>
    suspend fun updateStatus(tenantId: String, appointmentId: String, status: String): Result<Unit>
    suspend fun deleteAppointment(tenantId: String, appointmentId: String): Result<Unit>
}
