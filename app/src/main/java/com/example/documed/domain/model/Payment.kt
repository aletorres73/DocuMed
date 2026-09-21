package com.example.documed.domain.model

data class Payment(
    val paymentId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val date: Long = System.currentTimeMillis(),
    val amount: Double = 0.0,
    val method: String = "Efectivo",
    val concept: String = ""
)
