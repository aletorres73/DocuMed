package com.example.documed.domain.model

data class EvolutionImage(
    val original: String = "",
    val thumbnail: String = ""
)

data class Evolution(
    val evolutionId: String = "",
    val date: Long = System.currentTimeMillis(),
    val reason: String = "",
    val notes: String = "",
    val metrics: Map<String, Any> = emptyMap(),
    val images: List<EvolutionImage> = emptyList()
)
