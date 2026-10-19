package com.example.documed.domain.service

import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Servicio de validación y control de cuotas de uso según la suscripción del usuario.
 *
 * Estado de cuotas y enforcement actual:
 * 1. [canCreateClient] (`maxClients`): Se aplica activamente para cuentas en plan BASIC (hasta 150 clientes/pacientes).
 * 2. [canCreateAppointment] (`maxAppointmentsPerMonth`): Se aplica activamente para cuentas en plan BASIC (hasta 200 turnos por mes).
 * 3. `maxMonthlyClientPayments`, `maxClientHistoryEntries` y `maxHistoryPhotosStorageMb`:
 *    Están mapeados en el modelo de dominio [com.example.documed.domain.model.SubscriptionPlan] (con valor null como "Sin límite configurado"),
 *    pero su enforcement queda pendiente de la implementación de métricas de uso reales en backend/Firestore/Storage.
 */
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
