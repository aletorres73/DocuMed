package com.example.documed

import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.remote.dto.ClientDto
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
    fun subscriptionConfig_mapsCanonicalFieldsAndFiveQuotasCorrectly() {
        val firestoreData = mapOf(
            "exchangeRateUsdToArs" to 1000.0,
            "lastUpdateDate" to "2026-10-19T16:00:00.000Z",
            "paymentInfo" to mapOf(
                "cbu" to "00702340300004032633147",
                "alias" to "documed.galicia",
                "titular" to "DocuMed Argentina S.A."
            ),
            "plans" to mapOf(
                "basic" to mapOf(
                    "enable" to true,
                    "displayName" to "Plan Básico",
                    "priceUsd" to 12.0,
                    "priceAnnualUsd" to 120.0,
                    "priceArs" to 12000.0,
                    "priceAnnualArs" to 120000.0,
                    "maxClients" to 150L,
                    "maxAppointmentsPerMonth" to 200L,
                    "maxMonthlyClientPayments" to null,
                    "maxClientHistoryEntries" to null,
                    "maxHistoryPhotosStorageMb" to null
                ),
                "pro" to mapOf(
                    "enable" to true,
                    "displayName" to "Plan Profesional",
                    "priceUsd" to 28.0,
                    "priceAnnualUsd" to 280.0,
                    "priceArs" to 28000.0,
                    "priceAnnualArs" to 280000.0,
                    "maxClients" to 10000L,
                    "maxAppointmentsPerMonth" to 1000L,
                    "maxMonthlyClientPayments" to 500L,
                    "maxClientHistoryEntries" to 2000L,
                    "maxHistoryPhotosStorageMb" to 1024L
                )
            )
        )

        val config = SubscriptionConfigDto.fromMap(firestoreData).toDomain()

        assertEquals(1000.0, config.exchangeRateUsdToArs, 0.01)
        assertEquals("2026-10-19T16:00:00.000Z", config.lastUpdateDate)
        assertEquals("DocuMed Argentina S.A.", config.paymentInfo.accountHolder)

        assertEquals(2, config.plans.size)

        val basic = config.plans.first { it.id == "basic" }
        assertEquals("Plan Básico", basic.name)
        assertTrue(basic.enable)
        assertEquals(12.0, basic.priceUsd!!, 0.01)
        assertEquals(150, basic.maxClients)
        assertEquals(200, basic.maxAppointmentsPerMonth)
        assertNull(basic.maxMonthlyClientPayments)
        assertNull(basic.maxClientHistoryEntries)
        assertNull(basic.maxHistoryPhotosStorageMb)

        val pro = config.plans.first { it.id == "pro" }
        assertEquals("Plan Profesional", pro.name)
        assertEquals(10000, pro.maxClients)
        assertEquals(1000, pro.maxAppointmentsPerMonth)
        assertEquals(500, pro.maxMonthlyClientPayments)
        assertEquals(2000, pro.maxClientHistoryEntries)
        assertEquals(1024, pro.maxHistoryPhotosStorageMb)
    }

    @Test
    fun subscriptionConfig_resolvesLegacyMissingQuotasWithPlanDefaultsAndKeepsNullsForNewQuotas() {
        val legacyDocWithMissingFields = mapOf(
            "plans" to mapOf(
                "basic" to mapOf(
                    "displayName" to "Plan Básico"
                    // maxClients and maxAppointmentsPerMonth missing!
                ),
                "pro" to mapOf(
                    "displayName" to "Plan Pro"
                ),
                "team" to mapOf(
                    "displayName" to "Plan Equipo"
                )
            )
        )

        val config = SubscriptionConfigDto.fromMap(legacyDocWithMissingFields).toDomain()

        val basic = config.plans.first { it.id == "basic" }
        assertEquals(150, basic.maxClients)
        assertEquals(200, basic.maxAppointmentsPerMonth)
        assertNull(basic.maxMonthlyClientPayments)
        assertNull(basic.maxClientHistoryEntries)
        assertNull(basic.maxHistoryPhotosStorageMb)

        val pro = config.plans.first { it.id == "pro" }
        assertEquals(10000, pro.maxClients)
        assertEquals(1000, pro.maxAppointmentsPerMonth)

        val team = config.plans.first { it.id == "team" }
        assertEquals(10000, team.maxClients)
        assertEquals(5000, team.maxAppointmentsPerMonth)
    }

    @Test
    fun subscriptionConfig_prioritizesCanonicalEnableAndDisplayNameAndTitularOverLegacyAliases() {
        val dataWithConflictingAliases = mapOf(
            "paymentInfo" to mapOf(
                "titular" to "Titular Canónico",
                "accountHolder" to "Titular Legacy"
            ),
            "plans" to mapOf(
                "basic" to mapOf(
                    "enable" to false, // Canonical is false
                    "enabled" to true, // Legacy is true -> MUST BE OVERRIDDEN BY CANONICAL FALSE!
                    "displayName" to "Nombre Canónico",
                    "name" to "Nombre Legacy"
                )
            )
        )

        val config = SubscriptionConfigDto.fromMap(dataWithConflictingAliases).toDomain()

        assertEquals("Titular Canónico", config.paymentInfo.accountHolder)

        val basic = config.plans.first { it.id == "basic" }
        assertFalse("Canonical enable=false must prevail over enabled=true", basic.enable)
        assertEquals("Nombre Canónico", basic.name)
    }

    @Test
    fun subscriptionConfig_ignoresMdcAppLegacyFieldsAndDoesNotTranslateThemToDocuMedQuotas() {
        val mdcAppLegacyDoc = mapOf(
            "plans" to mapOf(
                "basic" to mapOf(
                    "displayName" to "Plan Básico",
                    "maxMonthlyOrders" to 999L, // MDCapp field -> MUST BE IGNORED
                    "storageMbLimit" to 5000L // MDCapp field -> MUST BE IGNORED
                )
            )
        )

        val config = SubscriptionConfigDto.fromMap(mdcAppLegacyDoc).toDomain()

        val basic = config.plans.first { it.id == "basic" }
        // Should resolve maxAppointmentsPerMonth to DocuMed basic default (200), NOT 999!
        assertEquals(200, basic.maxAppointmentsPerMonth)
        // Should NOT populate maxHistoryPhotosStorageMb with 5000 from storageMbLimit!
        assertNull(basic.maxHistoryPhotosStorageMb)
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
