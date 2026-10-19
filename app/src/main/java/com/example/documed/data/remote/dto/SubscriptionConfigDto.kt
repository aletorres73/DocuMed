package com.example.documed.data.remote.dto

import com.example.documed.domain.model.PaymentInfo
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.SubscriptionPlan
import com.google.firebase.firestore.PropertyName

data class PlanDto(
    val name: String = "",
    val displayName: String = "",
    @get:PropertyName("enable")
    val enable: Boolean = true,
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
    val priceArs: Double = 0.0,
    val priceAnnualArs: Double = 0.0,
    val maxClients: Int = 100,
    val maxAppointmentsPerMonth: Int = 200,
    val features: List<String> = emptyList(),
    @get:PropertyName("isPopular")
    val isPopular: Boolean = false,
    @get:PropertyName("popular")
    val popular: Boolean? = null
) {
    val isPlanEnabled: Boolean
        get() = enabled ?: isEnabled ?: active ?: isActive ?: habilitado ?: isHabilitado ?: enable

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
    val paymentInfo: PaymentInfoDto = PaymentInfoDto()
) {
    fun toDomain(): SubscriptionConfig {
        val planList = if (plans.isNotEmpty()) {
            plans.map { (key, dto) ->
                SubscriptionPlan(
                    id = key,
                    name = dto.displayName.ifBlank { dto.name.ifBlank { key.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } } },
                    enable = dto.isPlanEnabled,
                    priceArs = dto.priceArs,
                    priceAnnualArs = dto.priceAnnualArs,
                    maxClients = dto.maxClients,
                    maxAppointmentsPerMonth = dto.maxAppointmentsPerMonth,
                    features = dto.features,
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

        return SubscriptionConfig(plans = planList, paymentInfo = info)
    }

    companion object {
        fun getDefaultPlans(): List<SubscriptionPlan> {
            return listOf(
                SubscriptionPlan(
                    id = "BASIC",
                    name = "Básico",
                    priceArs = 12000.0,
                    priceAnnualArs = 120000.0,
                    maxClients = 100,
                    maxAppointmentsPerMonth = 200,
                    features = listOf("Hasta 100 pacientes/clientes", "Hasta 200 turnos por mes", "Historial de evoluciones"),
                    isPopular = false
                ),
                SubscriptionPlan(
                    id = "PRO",
                    name = "Profesional",
                    priceArs = 22000.0,
                    priceAnnualArs = 220000.0,
                    maxClients = 500,
                    maxAppointmentsPerMonth = 1000,
                    features = listOf("Hasta 500 pacientes/clientes", "Turnos ilimitados", "Cuentas corrientes y cobros", "Adjuntos de imágenes de evolución"),
                    isPopular = true
                ),
                SubscriptionPlan(
                    id = "TEAM",
                    name = "Equipo / Clínica",
                    priceArs = 45000.0,
                    priceAnnualArs = 450000.0,
                    maxClients = 2000,
                    maxAppointmentsPerMonth = 5000,
                    features = listOf("Pacientes ilimitados", "Múltiples profesionales", "Soporte prioritario", "Reportes avanzados"),
                    isPopular = false
                )
            )
        }

        fun fromMap(data: Map<String, Any?>?): SubscriptionConfigDto {
            if (data == null) return SubscriptionConfigDto()

            val rawPlans = data["plans"]
            val plansMap = mutableMapOf<String, PlanDto>()

            when (rawPlans) {
                is Map<*, *> -> {
                    rawPlans.forEach { (key, value) ->
                        if (key is String && value is Map<*, *>) {
                            val planDto = parsePlanDtoFromMap(key, value)
                            plansMap[key] = planDto
                        }
                    }
                }
                is List<*> -> {
                    rawPlans.forEachIndexed { index, item ->
                        if (item is Map<*, *>) {
                            val id = (item["id"] ?: item["key"] ?: item["name"] ?: "plan_$index").toString()
                            val planDto = parsePlanDtoFromMap(id, item)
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

            return SubscriptionConfigDto(plans = plansMap, paymentInfo = paymentInfoDto)
        }

        private fun parsePlanDtoFromMap(key: String, map: Map<*, *>): PlanDto {
            val name = map["name"]?.toString() ?: ""
            val displayName = map["displayName"]?.toString() ?: key

            val enabledFlag = parseBooleanFlag(map, "enabled", "isEnabled", "enable", "active", "isActive", "habilitado", "isHabilitado", "status") ?: true
            val popularFlag = parseBooleanFlag(map, "isPopular", "popular") ?: false

            val priceArs = parseDouble(map["priceArs"]) ?: 0.0
            val priceAnnualArs = parseDouble(map["priceAnnualArs"]) ?: 0.0
            val maxClients = parseInt(map["maxClients"]) ?: 100
            val maxAppointments = parseInt(map["maxAppointmentsPerMonth"])
                ?: parseInt(map["maxMonthlyOrders"])
                ?: parseInt(map["maxMonthlyBillings"])
                ?: 200

            val parsedFeatures = when (val f = map["features"]) {
                is List<*> -> f.mapNotNull { it?.toString() }
                is String -> f.split(",").map { it.trim() }.filter { it.isNotBlank() }
                else -> emptyList()
            }

            val features = if (parsedFeatures.isNotEmpty()) {
                parsedFeatures
            } else {
                listOfNotNull(
                    if (maxClients >= 10000) "Pacientes/clientes ilimitados" else "Hasta $maxClients pacientes/clientes",
                    if (maxAppointments >= 10000) "Turnos/movimientos ilimitados" else "Hasta $maxAppointments turnos por mes",
                    "Historial de evoluciones y registros"
                )
            }

            return PlanDto(
                name = name,
                displayName = displayName,
                enable = enabledFlag,
                priceArs = priceArs,
                priceAnnualArs = priceAnnualArs,
                maxClients = maxClients,
                maxAppointmentsPerMonth = maxAppointments,
                features = features,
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
