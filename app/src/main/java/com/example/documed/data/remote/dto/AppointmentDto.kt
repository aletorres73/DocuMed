package com.example.documed.data.remote.dto

import com.example.documed.domain.model.Appointment

data class AppointmentDto(
    val appointmentId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val dateTime: Long = System.currentTimeMillis(),
    val status: String = "scheduled",
    val notes: String = ""
) {
    fun toDomain(): Appointment {
        return Appointment(
            appointmentId = appointmentId,
            clientId = clientId,
            clientName = clientName,
            dateTime = dateTime,
            status = status,
            notes = notes
        )
    }

    companion object {
        fun fromDomain(appointment: Appointment): AppointmentDto {
            return AppointmentDto(
                appointmentId = appointment.appointmentId,
                clientId = appointment.clientId,
                clientName = appointment.clientName,
                dateTime = appointment.dateTime,
                status = appointment.status,
                notes = appointment.notes
            )
        }
    }
}
