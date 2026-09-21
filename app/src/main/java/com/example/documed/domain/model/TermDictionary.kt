package com.example.documed.domain.model

data class TermDictionary(
    val clientLabel: String,          // Ej: "Paciente", "Cliente", "Alumno", "Mascota"
    val clientPluralLabel: String,    // Ej: "Pacientes", "Clientes", "Alumnos", "Mascotas"
    val evolutionLabel: String,       // Ej: "Historia Clínica", "Ficha de Tratamiento"
    val reasonLabel: String,          // Ej: "Motivo de Consulta", "Zona / Servicio"
    val newClientTitle: String        // Ej: "Nuevo Paciente", "Nuevo Cliente"
)
