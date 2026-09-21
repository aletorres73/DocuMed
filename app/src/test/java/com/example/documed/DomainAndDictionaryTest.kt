package com.example.documed

import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.remote.dto.ClientDto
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
