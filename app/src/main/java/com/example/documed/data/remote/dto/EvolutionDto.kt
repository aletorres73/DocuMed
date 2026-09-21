package com.example.documed.data.remote.dto

import com.example.documed.domain.model.Evolution
import com.example.documed.domain.model.EvolutionImage

data class EvolutionImageDto(
    val original: String = "",
    val thumbnail: String = ""
)

data class EvolutionDto(
    val evolutionId: String = "",
    val date: Long = System.currentTimeMillis(),
    val reason: String = "",
    val notes: String = "",
    val metrics: Map<String, Any> = emptyMap(),
    val images: List<EvolutionImageDto> = emptyList()
) {
    fun toDomain(): Evolution {
        return Evolution(
            evolutionId = evolutionId,
            date = date,
            reason = reason,
            notes = notes,
            metrics = metrics,
            images = images.map { EvolutionImage(it.original, it.thumbnail) }
        )
    }

    companion object {
        fun fromDomain(evolution: Evolution): EvolutionDto {
            return EvolutionDto(
                evolutionId = evolution.evolutionId,
                date = evolution.date,
                reason = evolution.reason,
                notes = evolution.notes,
                metrics = evolution.metrics,
                images = evolution.images.map { EvolutionImageDto(it.original, it.thumbnail) }
            )
        }
    }
}
