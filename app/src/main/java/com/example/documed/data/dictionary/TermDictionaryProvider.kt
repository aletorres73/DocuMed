package com.example.documed.data.dictionary

import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.TermDictionary
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TermDictionaryProvider @Inject constructor() {
    fun getDictionary(category: BusinessCategory): TermDictionary {
        return when (category) {
            BusinessCategory.PODIATRY -> TermDictionary(
                clientLabel = "Paciente",
                clientPluralLabel = "Pacientes",
                evolutionLabel = "Historia Clínica",
                reasonLabel = "Motivo de Consulta",
                newClientTitle = "Nuevo Paciente"
            )
            BusinessCategory.AESTHETICS -> TermDictionary(
                clientLabel = "Cliente",
                clientPluralLabel = "Clientes",
                evolutionLabel = "Ficha de Tratamiento",
                reasonLabel = "Zona / Tratamiento",
                newClientTitle = "Nuevo Cliente"
            )
            BusinessCategory.FITNESS -> TermDictionary(
                clientLabel = "Alumno",
                clientPluralLabel = "Alumnos",
                evolutionLabel = "Ficha de Seguimiento",
                reasonLabel = "Objetivo / Evaluación",
                newClientTitle = "Nuevo Alumno"
            )
            BusinessCategory.TATTOO -> TermDictionary(
                clientLabel = "Cliente",
                clientPluralLabel = "Clientes",
                evolutionLabel = "Ficha de Tatuaje",
                reasonLabel = "Proyecto / Zona",
                newClientTitle = "Nuevo Cliente"
            )
            BusinessCategory.VET -> TermDictionary(
                clientLabel = "Mascota",
                clientPluralLabel = "Mascotas",
                evolutionLabel = "Historia Veterinaria",
                reasonLabel = "Síntoma / Motivo",
                newClientTitle = "Nueva Mascota"
            )
        }
    }
}
