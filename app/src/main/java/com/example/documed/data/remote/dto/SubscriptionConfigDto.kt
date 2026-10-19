package com.example.documed.data.remote.dto

import com.example.documed.domain.model.PaymentInfo
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.SubscriptionPlan
import com.google.firebase.firestore.PropertyName

data class PlanDto(
    val name: String? = null,
    val displayName: String? = null,
    @get:PropertyName("enable")
    val enable: Boolean? = null,
    @get:PropertyName("enabled")
    val enabled: Boolean? = null,
    @get:PropertyName("isEnabled")
    val isEnabled: Boolean? = null,
    @get:PropertyName("active")
    val active: Boolean? = null,
    @get:PropertyName("isActive")
    val isActive: Boolean? = null,
    @get:PropertyName("habilitado")
    val habilitado: Boolean? = null,
    @get:PropertyName("isHabilitado")
    val isHabilitado: Boolean? = null,
    val priceArs: Double? = null,
    val priceAnnualArs: Double? = null,
    val priceUsd: Double? = null,
    val priceAnnualUsd: Double? = null,
    val maxClients: Int? = null,
    val maxAppointmentsPerMonth: Int? = null,
    val maxMonthlyClientPayments: Int? = null,
    val maxClientHistoryEntries: Int? = null,
    val maxHistoryPhotosStorageMb: Int? = null,
    val features: List<String> = emptyList(),
    @get:PropertyName("isPopular")
    val isPopular: Boolean = false,
    @get:PropertyName("popular")
    val popular: Boolean? = null
) {
    /**
     * Precedencia estricta de disponibilidad:
     * 1. `enable` canónico si está presente.
     * 2. Alias de compatibilidad antiguos si `enable` no está especificado.
     * 3. Si no hay ningún indicador, por defecto es `true`.
     */
    val isPlanEnabled: Boolean
        get() = enable ?: enabled ?: isEnabled ?: active ?: isActive ?: habilitado ?: isHabilitado ?: true

    val isPlanPopular: Boolean
        get() = popular ?: isPopular
}

data class PaymentInfoDto(
    val cbu: String = "",
    val alias: String = "",
    val bankName: String = "",
    val accountHolder: String = "",
    @get:PropertyName("titular")
    val titular: String? = null,
    val cuit: String = ""
) {
    val resolvedAccountHolder: String
        get() = titular?.takeIf { it.isNotBlank() } ?: accountHolder
}

data class SubscriptionConfigDto(
    val plans: Map<String, PlanDto> = emptyMap(),
    val paymentInfo: PaymentInfoDto = PaymentInfoDto(),
    val exchangeRateUsdToArs: Double = 1000.0,
    val lastUpdateDate: String? = null
) {
    fun toDomain(): SubscriptionConfig {
        val planList = if (plans.isNotEmpty()) {
            plans.map { (key, dto) ->
                val resolvedMaxClients = dto.maxClients ?: getDefaultMaxClientsForPlan(key)
                val resolvedMaxAppointments = dto.maxAppointmentsPerMonth ?: getDefaultMaxAppointmentsForPlan(key)

                SubscriptionPlan(
                    id = key,
                    name = dto.displayName?.takeIf { it.isNotBlank() }
                        ?: dto.name?.takeIf { it.isNotBlank() }
                        ?: key.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
                    enable = dto.isPlanEnabled,
                    priceArs = dto.priceArs ?: 0.0,
                    priceAnnualArs = dto.priceAnnualArs ?: 0.0,
                    priceUsd = dto.priceUsd,
                    priceAnnualUsd = dto.priceAnnualUsd,
                    maxClients = resolvedMaxClients,
                    maxAppointmentsPerMonth = resolvedMaxAppointments,
                    maxMonthlyClientPayments = dto.maxMonthlyClientPayments,
                    maxClientHistoryEntries = dto.maxClientHistoryEntries,
                    maxHistoryPhotosStorageMb = dto.maxHistoryPhotosStorageMb,
                    features = dto.features.ifEmpty {
                        buildDefaultFeatures(resolvedMaxClients, resolvedMaxAppointments)
                    },
                    isPopular = dto.isPlanPopular
                )
            }
        } else {
            getDefaultPlans()
        }

        val info = PaymentInfo(
            cbu = paymentInfo.cbu,
            alias = paymentInfo.alias,
            bankName = paymentInfo.bankName,
            accountHolder = paymentInfo.resolvedAccountHolder,
            cuit = paymentInfo.cuit
        )

        return SubscriptionConfig(
            plans = planList,
            paymentInfo = info,
            exchangeRateUsdToArs = exchangeRateUsdToArs,
            lastUpdateDate = lastUpdateDate
        )
    }

    companion object {
        fun getDefaultMaxClientsForPlan(planId: String): Int {
            return when (planId.trim().lowercase()) {
                "basic" -> 150
                "pro" -> 10000
                "team" -> 10000
                else -> 150
            }
        }

        fun getDefaultMaxAppointmentsForPlan(planId: String): Int {
            return when (planId.trim().lowercase()) {
                "basic" -> 200
                "pro" -> 1000
                "team" -> 5000
                else -> 200
            }
        }

        private fun buildDefaultFeatures(maxClients: Int, maxAppointments: Int): List<String> {
            return listOfNotNull(
                if (maxClients >= 10000) "Pacientes/clientes ilimitados" else "Hasta $maxClients pacientes/clientes",
                if (maxAppointments >= 10000) "Turnos/movimientos ilimitados" else "Hasta $maxAppointments turnos por mes",
                "Historial de evoluciones y registros"
            )
        }

        fun getDefaultPlans(): List<SubscriptionPlan> {
            return listOf(
                SubscriptionPlan(
                    id = "basic",
                    name = "Básico",
                    priceArs = 12000.0,
                    priceAnnualArs = 120000.0,
                    priceUsd = 12.0,
                    priceAnnualUsd = 120.0,
                    maxClients = 150,
                    maxAppointmentsPerMonth = 200,
                    maxMonthlyClientPayments = null,
                    maxClientHistoryEntries = null,
                    maxHistoryPhotosStorageMb = null,
                    features = listOf("Hasta 150 pacientes/clientes", "Hasta 200 turnos por mes", "Historial de evoluciones"),
                    isPopular = false
                ),
                SubscriptionPlan(
                    id = "pro",
                    name = "Profesional",
                    priceArs = 22000.0,
                    priceAnnualArs = 220000.0,
                    priceUsd = 28.0,
                    priceAnnualUsd = 280.0,
                    maxClients = 10000,
                    maxAppointmentsPerMonth = 1000,
                    maxMonthlyClientPayments = null,
                    maxClientHistoryEntries = null,
                    maxHistoryPhotosStorageMb = null,
                    features = listOf("Pacientes/clientes ilimitados", "Hasta 1000 turnos por mes", "Cuentas corrientes y cobros", "Adjuntos de imágenes de evolución"),
                    isPopular = true
                ),
                SubscriptionPlan(
                    id = "team",
                    name = "Equipo / Clínica",
                    priceArs = 45000.0,
                    priceAnnualArs = 450000.0,
                    priceUsd = 75.0,
                    priceAnnualUsd = 750.0,
                    maxClients = 10000,
                    maxAppointmentsPerMonth = 5000,
                    maxMonthlyClientPayments = null,
                    maxClientHistoryEntries = null,
                    maxHistoryPhotosStorageMb = null,
                    features = listOf("Pacientes/clientes ilimitados", "Hasta 5000 turnos por mes", "Múltiples profesionales", "Soporte prioritario"),
                    isPopular = false
                )
            )
        }

        fun fromMap(data: Map<String, Any?>?): SubscriptionConfigDto {
            if (data == null) return SubscriptionConfigDto()

            val exchangeRateUsdToArs = parseDouble(data["exchangeRateUsdToArs"]) ?: 1000.0
            val lastUpdateDate = data["lastUpdateDate"]?.toString()

            val rawPlans = data["plans"]
            val plansMap = mutableMapOf<String, PlanDto>()

            when (rawPlans) {
                is Map<*, *> -> {
                    rawPlans.forEach { (key, value) ->
                        if (key is String && value is Map<*, *>) {
                            val planDto = parsePlanDtoFromMap(value)
                            plansMap[key] = planDto
                        }
                    }
                }
                is List<*> -> {
                    rawPlans.forEachIndexed { index, item ->
                        if (item is Map<*, *>) {
                            val id = (item["id"] ?: item["key"] ?: item["name"] ?: "plan_$index").toString()
                            val planDto = parsePlanDtoFromMap(item)
                            plansMap[id] = planDto
                        }
                    }
                }
            }

            val rawPaymentInfo = data["paymentInfo"] as? Map<*, *>
            val paymentInfoDto = PaymentInfoDto(
                cbu = rawPaymentInfo?.get("cbu")?.toString() ?: "",
                alias = rawPaymentInfo?.get("alias")?.toString() ?: "",
                bankName = rawPaymentInfo?.get("bankName")?.toString() ?: rawPaymentInfo?.get("banco")?.toString() ?: "",
                accountHolder = rawPaymentInfo?.get("accountHolder")?.toString() ?: "",
                titular = rawPaymentInfo?.get("titular")?.toString() ?: rawPaymentInfo?.get("titularCuenta")?.toString(),
                cuit = rawPaymentInfo?.get("cuit")?.toString() ?: ""
            )

            return SubscriptionConfigDto(
                plans = plansMap,
                paymentInfo = paymentInfoDto,
                exchangeRateUsdToArs = exchangeRateUsdToArs,
                lastUpdateDate = lastUpdateDate
            )
        }

        private fun parsePlanDtoFromMap(map: Map<*, *>): PlanDto {
            val displayName = map["displayName"]?.toString()?.takeIf { it.isNotBlank() }
            val name = map["name"]?.toString()?.takeIf { it.isNotBlank() }

            val canonicalEnable = parseBooleanFlag(map, "enable")
            val legacyEnable = parseBooleanFlag(map, "enabled", "isEnabled", "active", "isActive", "habilitado", "isHabilitado", "status")

            val popularFlag = parseBooleanFlag(map, "isPopular", "popular") ?: false

            val priceArs = parseDouble(map["priceArs"])
            val priceAnnualArs = parseDouble(map["priceAnnualArs"])
            val priceUsd = parseDouble(map["priceUsd"])
            val priceAnnualUsd = parseDouble(map["priceAnnualUsd"])

            // Leemos únicamente campos canónicos de DocuMed (ignoramos maxMonthlyOrders, storageMbLimit, etc.)
            val maxClients = parseInt(map["maxClients"])
            val maxAppointments = parseInt(map["maxAppointmentsPerMonth"])
            val maxMonthlyClientPayments = parseInt(map["maxMonthlyClientPayments"])
            val maxClientHistoryEntries = parseInt(map["maxClientHistoryEntries"])
            val maxHistoryPhotosStorageMb = parseInt(map["maxHistoryPhotosStorageMb"])

            val parsedFeatures = when (val f = map["features"]) {
                is List<*> -> f.mapNotNull { it?.toString() }
                is String -> f.split(",").map { it.trim() }.filter { it.isNotBlank() }
                else -> emptyList()
            }

            return PlanDto(
                name = name,
                displayName = displayName,
                enable = canonicalEnable,
                enabled = legacyEnable,
                priceArs = priceArs,
                priceAnnualArs = priceAnnualArs,
                priceUsd = priceUsd,
                priceAnnualUsd = priceAnnualUsd,
                maxClients = maxClients,
                maxAppointmentsPerMonth = maxAppointments,
                maxMonthlyClientPayments = maxMonthlyClientPayments,
                maxClientHistoryEntries = maxClientHistoryEntries,
                maxHistoryPhotosStorageMb = maxHistoryPhotosStorageMb,
                features = parsedFeatures,
                isPopular = popularFlag
            )
        }

        private fun parseBooleanFlag(map: Map<*, *>, vararg keys: String): Boolean? {
            for (key in keys) {
                if (map.containsKey(key)) {
                    val value = map[key]
                    when (value) {
                        is Boolean -> return value
                        is String -> {
                            val lower = value.trim().lowercase()
                            if (lower in listOf("false", "0", "disabled", "deshabilitado", "off", "no")) return false
                            if (lower in listOf("true", "1", "enabled", "habilitado", "on", "yes")) return true
                        }
                        is Number -> return value.toInt() != 0
                    }
                }
            }
            return null
        }

        private fun parseDouble(value: Any?): Double? {
            return when (value) {
                is Number -> value.toDouble()
                is String -> value.toDoubleOrNull()
                else -> null
            }
        }

        private fun parseInt(value: Any?): Int? {
            return when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                else -> null
            }
        }
    }
}
