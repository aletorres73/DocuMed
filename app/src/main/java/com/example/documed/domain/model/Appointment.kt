package com.example.documed.domain.model

data class Appointment(
    val appointmentId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val dateTime: Long = System.currentTimeMillis(),
    val status: String = "scheduled", // "scheduled", "completed", "cancelled"
    val notes: String = ""
)
