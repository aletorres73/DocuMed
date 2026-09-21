package com.example.documed.domain.model

enum class BusinessCategory(
    val id: String,
    val displayName: String
) {
    PODIATRY("podiatry", "Podología"),
    AESTHETICS("aesthetics", "Estética"),
    FITNESS("fitness", "Fitness / Entrenamiento"),
    TATTOO("tattoo", "Tatuajes / Piercing"),
    VET("vet", "Veterinaria");

    companion object {
        fun fromId(id: String): BusinessCategory {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: PODIATRY
        }
    }
}
