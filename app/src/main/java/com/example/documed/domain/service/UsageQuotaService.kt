package com.example.documed.domain.service

import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageQuotaService @Inject constructor() {

    fun resolvePlanTier(user: User?): String {
        if (user == null) return "EXPIRED"
        if (user.isManuallyEnabled) return "PRO"

        val now = System.currentTimeMillis()
        if (user.subscriptionExpiresAt > now) {
            return if (user.activePlanTier.isNotBlank()) {
                user.activePlanTier.uppercase()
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

    fun canCreateClient(user: User?, currentClientCount: Int, config: SubscriptionConfig): Boolean {
        if (!isSubscriptionActive(user)) return false
        val tier = resolvePlanTier(user)
        if (tier == "PRO_TRIAL" || tier == "PRO" || tier == "TEAM") return true

        val plan = config.plans.find { it.id.equals(tier, ignoreCase = true) } ?: return true
        return currentClientCount < plan.maxClients
    }

    fun canCreateAppointment(user: User?, currentMonthlyAppointments: Int, config: SubscriptionConfig): Boolean {
        if (!isSubscriptionActive(user)) return false
        val tier = resolvePlanTier(user)
        if (tier == "PRO_TRIAL" || tier == "PRO" || tier == "TEAM") return true

        val plan = config.plans.find { it.id.equals(tier, ignoreCase = true) } ?: return true
        return currentMonthlyAppointments < plan.maxAppointmentsPerMonth
    }
}
