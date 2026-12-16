package com.teqmed.teqruta.data.local

import androidx.room.withTransaction
import com.teqmed.teqruta.data.local.entity.Jornada
import com.teqmed.teqruta.data.local.entity.Traslado
import com.teqmed.teqruta.data.remote.CatalogosDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Jornada con sus traslados. */
data class JornadaConTraslados(val jornada: Jornada, val traslados: List<Traslado>)

/**
 * Fuente de datos de las pantallas: la base local Room. Todo se lee de aquí y toda escritura
 * queda primero aquí, marcada como pendiente, para que la app funcione igual sin conexión.
 * [alEscribir] avisa al sincronizador que hay algo nuevo que enviar al servidor.
 */
class DatosLocales(
    private val db: AppDatabase,
    private val alEscribir: () -> Unit = {}
) {

    // ------------------------------------------------------------------ catálogo

    /** Catálogo tal como lo bajó la última sincronización (el servidor es el dueño de estos datos). */
    fun observarCatalogo(): Flow<CatalogosDto> = combine(
        db.usuarioDao().observarTodos(),
        db.vehiculoDao().observarTodos(),
        db.destinoDao().observarTodos(),
        db.tramoDao().observarTodos(),
        db.tarifaDao().observarHistorial()
    ) { usuarios, vehiculos, destinos, tramos, tarifas ->
        CatalogosDto(usuarios, vehiculos, destinos, tramos, tarifas)
    }

    suspend fun catalogo(): CatalogosDto = observarCatalogo().first()

    /** Opciones de las listas desplegables, tal como las bajó la última sincronización. */
    fun observarOpciones(): Flow<Opciones> = db.opcionDao().observarTodas().map(::Opciones)

    // ------------------------------------------------------------------ jornadas

    fun observarJornadas(): Flow<List<JornadaConTraslados>> = combine(
        db.jornadaDao().observarTodas(),
        db.trasladoDao().observarTodos()
    ) { jornadas, traslados ->
        val porJornada = traslados.groupBy { it.jornadaId }
        jornadas.map { JornadaConTraslados(it, porJornada[it.id].orEmpty()) }
    }

    suspend fun jornadas(): List<JornadaConTraslados> = observarJornadas().first()

    /**
     * Guarda la jornada con sus traslados y la marca como pendiente de enviar. Una jornada o
     * traslado nuevo (id 0) recibe aquí su id local; el servidor los reconoce por su uuid.
     */
    suspend fun guardarJornada(jornada: Jornada, traslados: List<Traslado>): JornadaConTraslados {
        val guardada = db.withTransaction {
            val marcada = jornada.copy(actualizadoEn = System.currentTimeMillis(), pendienteSync = true)
            val id = if (marcada.id == 0L) {
                db.jornadaDao().insertar(marcada)
            } else {
                db.jornadaDao().actualizar(marcada)
                marcada.id
            }
            val guardados = traslados.map { t ->
                val conJornada = t.copy(jornadaId = id)
                if (conJornada.id == 0L) {
                    conJornada.copy(id = db.trasladoDao().insertar(conJornada))
                } else {
                    db.trasladoDao().actualizar(conJornada)
                    conJornada
                }
            }
            JornadaConTraslados(marcada.copy(id = id), guardados)
        }
        alEscribir()
        return guardada
    }

    /** Km final de la última jornada cerrada del vehículo que hay en el teléfono. */
    suspend fun ultimoKm(vehiculoId: Long): Int? = db.jornadaDao().obtenerUltimoKmFinal(vehiculoId)
}
