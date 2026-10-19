package com.example.documed.domain.service

import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.SubscriptionPlan
import com.example.documed.domain.model.User
import com.example.documed.domain.repository.AppointmentRepository
import com.example.documed.domain.repository.ClientRepository
import com.example.documed.util.AppLogger
import kotlinx.coroutines.flow.firstOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

sealed interface QuotaCheckResult {
    data object Allowed : QuotaCheckResult
    data class LimitReached(
        val limit: Int,
        val current: Int,
        val resourceName: String,
        val activePlanId: String = "basic"
    ) : QuotaCheckResult
}

data class ResourceUsage(
    val current: Int = 0,
    val limit: Int? = null,
    val resourceName: String
) {
    val isUnlimited: Boolean
        get() = limit == null || limit >= 10000

    val isLimitReached: Boolean
        get() = limit != null && current >= limit
}

data class PlanUsageStats(
    val activeTier: String,
    val clientUsage: ResourceUsage,
    val appointmentUsage: ResourceUsage,
    val daysRemaining: Long,
    val isError: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Servicio de validación y control de cuotas de uso según la suscripción del usuario.
 */
@Singleton
class UsageQuotaService @Inject constructor(
    private val clientRepository: ClientRepository,
    private val appointmentRepository: AppointmentRepository
) {

    fun resolvePlanTier(user: User?): String {
        if (user == null) return "EXPIRED"
        if (user.isManuallyEnabled) return "PRO"

        val now = System.currentTimeMillis()
        if (user.subscriptionExpiresAt > now) {
            return if (user.activePlanTier.isNotBlank()) {
                val rawTier = user.activePlanTier.trim().lowercase()
                if (rawTier == "professional") "PRO" else rawTier.uppercase()
            } else {
                "PRO_TRIAL"
            }
        }

        return "EXPIRED"
    }

    fun isSubscriptionActive(user: User?): Boolean {
        return resolvePlanTier(user) != "EXPIRED"
    }

    fun getDaysRemaining(user: User?): Long {
        if (user == null || user.isManuallyEnabled) return 999L
        val diffMs = user.subscriptionExpiresAt - System.currentTimeMillis()
        if (diffMs <= 0) return 0L
        return diffMs / (1000 * 60 * 60 * 24)
    }

    suspend fun getUsageStats(
        tenantId: String,
        user: User?,
        config: SubscriptionConfig
    ): PlanUsageStats {
        val tier = resolvePlanTier(user)
        val daysRem = getDaysRemaining(user)
        val plan = findPlan(tier, config)

        if (tenantId.isBlank()) {
            return PlanUsageStats(
                activeTier = tier,
                clientUsage = ResourceUsage(current = 0, limit = plan?.maxClients, resourceName = "Clientes"),
                appointmentUsage = ResourceUsage(current = 0, limit = plan?.maxAppointmentsPerMonth, resourceName = "Turnos del mes"),
                daysRemaining = daysRem
            )
        }

        return try {
            val clientsList = clientRepository.getClients(tenantId).firstOrNull() ?: emptyList()
            val clientCount = clientsList.size

            val appointmentsList = appointmentRepository.getAppointments(tenantId).firstOrNull() ?: emptyList()
            val now = LocalDate.now()
            val currentYear = now.year
            val currentMonth = now.month

            val monthlyAppointmentsCount = appointmentsList.count { app ->
                if (app.status.equals("cancelled", ignoreCase = true)) return@count false
                if (app.dateTime <= 0) return@count false

                val appDate = Instant.ofEpochMilli(app.dateTime)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()

                appDate.year == currentYear && appDate.month == currentMonth
            }

            PlanUsageStats(
                activeTier = tier,
                clientUsage = ResourceUsage(
                    current = clientCount,
                    limit = plan?.maxClients,
                    resourceName = "Clientes / Pacientes"
                ),
                appointmentUsage = ResourceUsage(
                    current = monthlyAppointmentsCount,
                    limit = plan?.maxAppointmentsPerMonth,
                    resourceName = "Turnos este mes"
                ),
                daysRemaining = daysRem,
                isError = false
            )
        } catch (e: Exception) {
            AppLogger.e("UsageQuotaService", "Error calculando estadísticas de cuota", e)
            PlanUsageStats(
                activeTier = tier,
                clientUsage = ResourceUsage(current = 0, limit = plan?.maxClients, resourceName = "Clientes / Pacientes"),
                appointmentUsage = ResourceUsage(current = 0, limit = plan?.maxAppointmentsPerMonth, resourceName = "Turnos este mes"),
                daysRemaining = daysRem,
                isError = true,
                errorMessage = e.localizedMessage ?: "Error al cargar consumo"
            )
        }
    }

    suspend fun checkCanAddClient(
        tenantId: String,
        user: User?,
        config: SubscriptionConfig
    ): QuotaCheckResult {
        if (!isSubscriptionActive(user)) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = 0,
                resourceName = "Clientes (Suscripción Vencida)",
                activePlanId = resolvePlanTier(user)
            )
        }

        val stats = getUsageStats(tenantId, user, config)
        if (stats.isError) {
            return QuotaCheckResult.Allowed
        }

        val limit = stats.clientUsage.limit ?: return QuotaCheckResult.Allowed
        val current = stats.clientUsage.current

        return if (current < limit) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = limit,
                current = current,
                resourceName = "Clientes / Pacientes",
                activePlanId = stats.activeTier
            )
        }
    }

    suspend fun checkCanAddAppointment(
        tenantId: String,
        user: User?,
        config: SubscriptionConfig
    ): QuotaCheckResult {
        if (!isSubscriptionActive(user)) {
            return QuotaCheckResult.LimitReached(
                limit = 0,
                current = 0,
                resourceName = "Turnos (Suscripción Vencida)",
                activePlanId = resolvePlanTier(user)
            )
        }

        val stats = getUsageStats(tenantId, user, config)
        if (stats.isError) {
            return QuotaCheckResult.Allowed
        }

        val limit = stats.appointmentUsage.limit ?: return QuotaCheckResult.Allowed
        val current = stats.appointmentUsage.current

        return if (current < limit) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.LimitReached(
                limit = limit,
                current = current,
                resourceName = "Turnos este mes",
                activePlanId = stats.activeTier
            )
        }
    }

    private fun findPlan(tier: String, config: SubscriptionConfig): SubscriptionPlan? {
        val normalizedTier = when (tier.trim().lowercase()) {
            "professional" -> "pro"
            else -> tier.trim().lowercase()
        }

        val found = config.plans.find {
            it.id.equals(normalizedTier, ignoreCase = true) || it.id.equals(tier, ignoreCase = true)
        }
        if (found != null) return found

        return when (normalizedTier) {
            "pro_trial", "pro" -> SubscriptionPlan(id = "pro", name = "Profesional", maxClients = 10000, maxAppointmentsPerMonth = 1000)
            "team" -> SubscriptionPlan(id = "team", name = "Equipo", maxClients = 10000, maxAppointmentsPerMonth = 5000)
            "basic" -> SubscriptionPlan(id = "basic", name = "Básico", maxClients = 150, maxAppointmentsPerMonth = 200)
            else -> null
        }
    }
}
