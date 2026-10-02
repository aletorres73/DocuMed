package com.example.documed.domain.model

data class Client(
    val clientId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val identification: String = "",
    val birthDate: Long = 0L,
    val alerts: List<String> = emptyList(),
    val balance: Double = 0.0,
    val photoUrl: String = "",
    val searchKeywords: List<String> = emptyList()
)
