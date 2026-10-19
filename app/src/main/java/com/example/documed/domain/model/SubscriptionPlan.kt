package com.example.documed.domain.model

data class SubscriptionPlan(
    val id: String = "pro",
    val name: String = "Profesional",
    val enable: Boolean = true,
    val priceArs: Double = 15000.0,
    val priceAnnualArs: Double = 150000.0,
    val priceUsd: Double? = null,
    val priceAnnualUsd: Double? = null,
    val maxClients: Int = 500,
    val maxAppointmentsPerMonth: Int = 1000,
    val maxMonthlyClientPayments: Int? = null,
    val maxClientHistoryEntries: Int? = null,
    val maxHistoryPhotosStorageMb: Int? = null,
    val features: List<String> = emptyList(),
    val isPopular: Boolean = false
) {
    fun getFormattedMonthlyPrice(): String = "$${String.format("%,.0f", priceArs)} ARS / mes"
    fun getFormattedAnnualPrice(): String = "$${String.format("%,.0f", priceAnnualArs)} ARS / año"
}

data class PaymentInfo(
    val cbu: String = "",
    val alias: String = "",
    val bankName: String = "",
    val accountHolder: String = "",
    val cuit: String = ""
)

data class SubscriptionConfig(
    val plans: List<SubscriptionPlan> = emptyList(),
    val paymentInfo: PaymentInfo = PaymentInfo(),
    val exchangeRateUsdToArs: Double = 1000.0,
    val lastUpdateDate: String? = null
)
