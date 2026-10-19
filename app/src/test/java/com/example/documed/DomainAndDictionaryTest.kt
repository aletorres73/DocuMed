package com.example.documed

import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.remote.dto.ClientDto
import com.example.documed.data.remote.dto.PlanDto
import com.example.documed.data.remote.dto.SubscriptionConfigDto
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Client
import org.junit.Assert.*
import org.junit.Test

class DomainAndDictionaryTest {

    @Test
    fun termDictionaryProvider_returnsCorrectTermsForPodiatry() {
        val provider = TermDictionaryProvider()
        val dict = provider.getDictionary(BusinessCategory.PODIATRY)

        assertEquals("Paciente", dict.clientLabel)
        assertEquals("Pacientes", dict.clientPluralLabel)
        assertEquals("Historia Clínica", dict.evolutionLabel)
        assertEquals("Motivo de Consulta", dict.reasonLabel)
    }

    @Test
    fun termDictionaryProvider_returnsCorrectTermsForFitness() {
        val provider = TermDictionaryProvider()
        val dict = provider.getDictionary(BusinessCategory.FITNESS)

        assertEquals("Alumno", dict.clientLabel)
        assertEquals("Alumnos", dict.clientPluralLabel)
        assertEquals("Ficha de Seguimiento", dict.evolutionLabel)
    }

    @Test
    fun termDictionaryProvider_returnsCorrectTermsForTattoo() {
        val provider = TermDictionaryProvider()
        val dict = provider.getDictionary(BusinessCategory.TATTOO)

        assertEquals("Cliente", dict.clientLabel)
        assertEquals("Ficha de Tatuaje", dict.evolutionLabel)
        assertEquals("Proyecto / Zona", dict.reasonLabel)
    }

    @Test
    fun subscriptionConfig_mapsEnabledStateAndScriptDisplayName() {
        val config = SubscriptionConfigDto(
            plans = mapOf(
                "basic" to PlanDto(displayName = "Plan Basico", enable = false),
                "pro" to PlanDto(displayName = "Plan Profesional")
            )
        ).toDomain()

        val basic = config.plans.first { it.id == "basic" }
        val pro = config.plans.first { it.id == "pro" }
        assertEquals("Plan Basico", basic.name)
        assertFalse(basic.enable)
        assertTrue(pro.enable)
    }

    @Test
    fun subscriptionConfig_parsesExactFirestoreDocumentStructureCorrectly() {
        // Exact user Firestore document representation
        val userFirestoreData = mapOf(
            "exchangeRateUsdToArs" to 1555L,
            "lastUpdateDate" to "2026-10-19T15:36:08.759Z",
            "paymentInfo" to mapOf(
                "alias" to "aletorres73.galicia",
                "cbu" to "00702340300004032633147",
                "titular" to "Torres Miguel Alejandro"
            ),
            "plans" to mapOf(
                "basic" to mapOf(
                    "displayName" to "Plan Básico",
                    "enable" to true,
                    "maxClients" to 150L,
                    "maxMonthlyOrders" to 250L,
                    "priceArs" to 18660L,
                    "priceAnnualArs" to 186600L
                ),
                "pro" to mapOf(
                    "displayName" to "Plan Profesional",
                    "enable" to false,
                    "maxClients" to 10000L,
                    "maxMonthlyOrders" to 10000L,
                    "priceArs" to 43540L,
                    "priceAnnualArs" to 435400L
                ),
                "team" to mapOf(
                    "displayName" to "Plan Equipo",
                    "enable" to true,
                    "maxClients" to 10000L,
                    "maxMonthlyOrders" to 10000L,
                    "priceArs" to 116625L,
                    "priceAnnualArs" to 1166250L
                )
            )
        )

        val config = SubscriptionConfigDto.fromMap(userFirestoreData).toDomain()

        // 1. Payment info checks
        assertEquals("00702340300004032633147", config.paymentInfo.cbu)
        assertEquals("aletorres73.galicia", config.paymentInfo.alias)
        assertEquals("Torres Miguel Alejandro", config.paymentInfo.accountHolder)

        // 2. Plans count and filtering enabled plans
        assertEquals(3, config.plans.size)

        val enabledPlans = config.plans.filter { it.enable }
        assertEquals(2, enabledPlans.size) // Only basic and team, since pro is false!

        val basic = config.plans.first { it.id == "basic" }
        val pro = config.plans.first { it.id == "pro" }
        val team = config.plans.first { it.id == "team" }

        assertTrue(basic.enable)
        assertEquals(18660.0, basic.priceArs, 0.01)
        assertEquals(150, basic.maxClients)
        assertEquals(250, basic.maxAppointmentsPerMonth)

        assertFalse("Pro plan should be disabled", pro.enable)
        assertEquals(43540.0, pro.priceArs, 0.01)

        assertTrue(team.enable)
        assertEquals(116625.0, team.priceArs, 0.01)
    }

    @Test
    fun clientDto_conversionToDomainAndBack_isAccurate() {
        val client = Client(
            clientId = "c123",
            fullName = "Juan Pérez",
            phone = "+5411223344",
            identification = "12345678",
            alerts = listOf("Diabético"),
            balance = 1500.0
        )

        val dto = ClientDto.fromDomain(client)
        val domainBack = dto.toDomain()

        assertEquals(client.clientId, domainBack.clientId)
        assertEquals(client.fullName, domainBack.fullName)
        assertEquals(client.alerts, domainBack.alerts)
        assertEquals(client.balance, domainBack.balance, 0.01)
    }
}
