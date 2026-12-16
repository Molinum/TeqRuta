package com.teqmed.teqruta.data.local.entity

import androidx.room.Embedded
import com.teqmed.teqruta.domain.perfil.JornadaVista
import com.teqmed.teqruta.domain.perfil.Perfil

/** Resultado de consulta: una jornada con los datos de su técnico y vehículo y totales de sus traslados. */
data class JornadaResumen(
    @Embedded val jornada: Jornada,
    val tecnicoNombre: String,
    /** Jefe a cargo del técnico (RN-15). */
    val jefeId: Long?,
    val vehiculoDescripcion: String,
    val vehiculoPatente: String,
    val totalTraslados: Int,
    /** Traslados con desviación o no catalogados. */
    val conAlerta: Int,
    val costoTotal: Double
) {
    val tieneAlerta get() = conAlerta > 0

    /** Lo que un [Perfil] necesita para decidir si puede ver o revisar esta jornada. */
    val vista get() = JornadaVista(jornada.tecnicoId, jefeId, jornada.estado)
}
