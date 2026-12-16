package com.teqmed.teqruta.data.local.entity

import androidx.room.Entity

/**
 * Opción de una lista desplegable (rol, tipo de destino, tipo de vehículo, combustible o motivo
 * de desvío). Llega del servidor con el catálogo; [codigo] es el nombre del enum de Kotlin.
 */
@Entity(tableName = "opciones", primaryKeys = ["grupo", "codigo"])
data class Opcion(
    val grupo: String,
    val codigo: String,
    val etiqueta: String,
    val orden: Int
)
