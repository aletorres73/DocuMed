package com.example.documed.data.remote.dto

import com.example.documed.domain.model.PaymentInfo
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.SubscriptionPlan

data class PlanDto(
    val name: String = "",
    val priceArs: Double = 0.0,
    val priceAnnualArs: Double = 0.0,
    val maxClients: Int = 100,
    val maxAppointmentsPerMonth: Int = 200,
    val features: List<String> = emptyList(),
    val isPopular: Boolean = false
)

data class PaymentInfoDto(
    val cbu: String = "",
    val alias: String = "",
    val bankName: String = "",
    val accountHolder: String = "",
    val cuit: String = ""
)

data class SubscriptionConfigDto(
    val plans: Map<String, PlanDto> = emptyMap(),
    val paymentInfo: PaymentInfoDto = PaymentInfoDto()
) {
    fun toDomain(): SubscriptionConfig {
        val planList = if (plans.isNotEmpty()) {
            plans.map { (key, dto) ->
                SubscriptionPlan(
                    id = key,
                    name = dto.name.ifBlank { key.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } },
                    priceArs = dto.priceArs,
                    priceAnnualArs = dto.priceAnnualArs,
                    maxClients = dto.maxClients,
                    maxAppointmentsPerMonth = dto.maxAppointmentsPerMonth,
                    features = dto.features,
                    isPopular = dto.isPopular
                )
            }
        } else {
            getDefaultPlans()
        }

        val info = PaymentInfo(
            cbu = paymentInfo.cbu,
            alias = paymentInfo.alias,
            bankName = paymentInfo.bankName,
            accountHolder = paymentInfo.accountHolder,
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
    }
}
