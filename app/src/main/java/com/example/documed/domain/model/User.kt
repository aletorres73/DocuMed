package com.example.documed.domain.model

data class User(
    val uid: String = "",
    val name: String = "",
    val lastName: String = "",
    val email: String = "",
    val isNewUser: Boolean = true,
    val subscriptionExpiresAt: Long = 0L,
    val isManuallyEnabled: Boolean = false,
    val isEmailVerified: Boolean = false,
    val activePlanTier: String = "",
    val searchTerms: List<String> = emptyList(),
    val appType: String = "documed"
)
