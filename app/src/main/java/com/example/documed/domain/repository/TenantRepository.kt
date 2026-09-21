package com.example.documed.domain.repository

import com.example.documed.domain.model.Tenant

interface TenantRepository {
    suspend fun getTenant(tenantId: String): Result<Tenant?>
    suspend fun createOrUpdateTenant(tenant: Tenant): Result<Unit>
}
