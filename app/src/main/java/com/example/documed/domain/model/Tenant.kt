package com.example.documed.domain.model

data class Tenant(
    val tenantId: String = "",
    val ownerId: String = "",
    val businessName: String = "",
    val businessCategory: BusinessCategory = BusinessCategory.PODIATRY,
    val subscriptionStatus: String = "active", // "active", "trial", "past_due"
    val createdAt: Long = System.currentTimeMillis()
)
