package com.example.documed.data.remote.dto

import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Tenant

data class TenantDto(
    val tenantId: String = "",
    val ownerId: String = "",
    val businessName: String = "",
    val businessCategory: String = "podiatry",
    val subscriptionStatus: String = "active",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Tenant {
        return Tenant(
            tenantId = tenantId,
            ownerId = ownerId,
            businessName = businessName,
            businessCategory = BusinessCategory.fromId(businessCategory),
            subscriptionStatus = subscriptionStatus,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromDomain(tenant: Tenant): TenantDto {
            return TenantDto(
                tenantId = tenant.tenantId,
                ownerId = tenant.ownerId,
                businessName = tenant.businessName,
                businessCategory = tenant.businessCategory.id,
                subscriptionStatus = tenant.subscriptionStatus,
                createdAt = tenant.createdAt
            )
        }
    }
}
