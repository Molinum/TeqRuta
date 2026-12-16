package com.teqmed.teqruta.data.sync

import android.content.SharedPreferences
import android.util.Log
import androidx.room.withTransaction
import com.teqmed.teqruta.data.local.AppDatabase
import com.teqmed.teqruta.data.local.entity.Jornada
import com.teqmed.teqruta.data.remote.CatalogosDto
import com.teqmed.teqruta.data.remote.JornadaDto
import com.teqmed.teqruta.data.remote.TeqRutaApi
import com.teqmed.teqruta.data.remote.aDto
import com.teqmed.teqruta.data.remote.aEntidad
import com.teqmed.teqruta.data.remote.mensajeDeError
import com.teqmed.teqruta.data.repository.FotoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Estado de la última sincronización, para el botón de la barra superior. */
sealed interface EstadoConexion {
    data object Inactiva : EstadoConexion
    data object Cargando : EstadoConexion
    data class Ok(val hora: Long) : EstadoConexion
    data class Error(val mensaje: String) : EstadoConexion
}

/**
 * Mantiene Room al día con la API. Cada sincronización:
 *  1. baja el catálogo (usuarios, vehículos, destinos, tramos, tarifas y las opciones de las
 *     listas desplegables: el servidor manda),
 *  2. sube las jornadas con cambios pendientes, primero sus fotos,
 *  3. baja las jornadas que el usuario puede ver y que cambiaron desde la última vez.
 *
 * Sin conexión no se pierde nada: lo pendiente queda marcado en Room y se envía en la próxima
 * sincronización, que se lanza al escribir, al volver la red, con el botón de actualizar o sola
 * al rato si la anterior falló.
 */
class Sincronizador(
    private val db: AppDatabase,
    private val api: () -> TeqRutaApi,
    private val fotos: FotoRepository,
    private val prefs: SharedPreferences
) {
    private companion object {
        const val TAG = "TeqRutaSync"
        const val REINTENTO_MS = 30_000L
        const val CLAVE_DESDE = "desde_"
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var reintento: Job? = null

    private val _estado = MutableStateFlow<EstadoConexion>(EstadoConexion.Inactiva)
    val estado: StateFlow<EstadoConexion> = _estado.asStateFlow()

    /** Cuántas jornadas tienen cambios que aún no llegan al servidor. */
    val pendientes: Flow<Int> = db.jornadaDao().observarCantidadPendientes()

    /** Usuario con sesión iniciada: define qué jornadas se bajan (RN-15). */
    @Volatile
    var usuarioId: Long? = null

    /** Pide una sincronización en segundo plano; no bloquea ni falla si no hay conexión. */
    fun solicitar() {
        alcance.launch { sincronizar() }
    }

    /** Como [sincronizar], pero no se cancela si la pantalla que la pidió se cierra. */
    suspend fun sincronizarAhora(): Result<Unit> = alcance.async { sincronizar() }.await()

    suspend fun sincronizar(): Result<Unit> = mutex.withLock {
        _estado.value = EstadoConexion.Cargando
        try {
            aplicarCatalogo(api().catalogos())
            val rechazo = subirPendientes()
            bajarJornadas()
            if (rechazo != null) throw IllegalStateException(rechazo)
            _estado.value = EstadoConexion.Ok(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Sincronización fallida", e)
            _estado.value = EstadoConexion.Error(mensajeDeError(e))
            if (e is IOException) programarReintento()
            Result.failure(e)
        }
    }

    /** Solo el catálogo, para los mantenedores del administrador (que trabajan con conexión). */
    suspend fun bajarCatalogo() {
        aplicarCatalogo(api().catalogos())
    }

    /** Km final más reciente del vehículo según el servidor; null si no hay conexión. */
    suspend fun ultimoKmRemoto(vehiculoId: Long): Int? = try {
        api().ultimoKm(vehiculoId).kmFinal
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /**
     * Al cerrar sesión se borra la copia local de las jornadas ya enviadas. Las pendientes se
     * conservan y se envían cuando su técnico vuelva a entrar.
     */
    suspend fun limpiarAlCerrarSesion() = mutex.withLock {
        db.jornadaDao().eliminarSincronizadas()
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(CLAVE_DESDE) }.forEach { editor.remove(it) }
        editor.apply()
        usuarioId = null
    }

    private fun programarReintento() {
        reintento?.cancel()
        reintento = alcance.launch {
            delay(REINTENTO_MS)
            sincronizar()
        }
    }

    private suspend fun aplicarCatalogo(c: CatalogosDto) = db.withTransaction {
        db.usuarioDao().upsertTodos(c.usuarios)
        db.vehiculoDao().upsertTodos(c.vehiculos)
        db.destinoDao().upsertTodos(c.destinos)
        db.tramoDao().upsertTodos(c.tramos)
        db.tarifaDao().upsertTodos(c.tarifas)
        db.opcionDao().upsertTodas(c.opciones)
    }

    /**
     * Envía cada jornada pendiente. Si el servidor rechaza una (por ejemplo, el vehículo ya
     * estaba en uso), se sigue con las demás y se devuelve su mensaje; sin red, se corta aquí.
     */
    private suspend fun subirPendientes(): String? {
        var rechazo: String? = null
        for (pendiente in db.jornadaDao().obtenerPendientes()) {
            val jornada = subirFotos(pendiente)
            val traslados = db.trasladoDao().obtenerPorJornada(jornada.id)
            try {
                val respuesta = api().subirJornada(jornada.uuid, jornada.aDto(traslados))
                db.withTransaction {
                    val actual = db.jornadaDao().obtenerPorId(jornada.id)
                    if (ReglasSincronizacion.quedaSincronizada(jornada, actual)) {
                        // Se guarda la respuesta: trae los costos que recalculó el servidor
                        guardarDelServidor(respuesta, jornada.id)
                    }
                }
            } catch (e: HttpException) {
                if (e.code() == 401) throw e
                Log.w(TAG, "El servidor rechazó la jornada ${jornada.uuid}", e)
                if (rechazo == null) rechazo = mensajeDeError(e)
            }
        }
        return rechazo
    }

    /**
     * Sube las fotos que siguen en el teléfono y deja en Room el nombre que les dio el servidor.
     * La misma foto puede ser la del cierre de la jornada y la de la llegada del último traslado.
     */
    private suspend fun subirFotos(jornada: Jornada): Jornada {
        val subidas = mutableMapOf<String, String>()
        suspend fun subir(uri: String?): String? =
            if (ReglasSincronizacion.esFotoLocal(uri)) subidas.getOrPut(uri!!) { fotos.subir(uri) } else uri

        val traslados = db.trasladoDao().obtenerPorJornada(jornada.id)
        val conFotos = jornada.copy(fotoInicioUri = subir(jornada.fotoInicioUri), fotoCierreUri = subir(jornada.fotoCierreUri))
        val trasladosConFotos = traslados.map { it.copy(fotoUri = subir(it.fotoUri)) }
        if (subidas.isEmpty()) return jornada

        // Se actualiza sin tocar actualizadoEn: solo cambió dónde está la foto
        db.withTransaction {
            db.jornadaDao().actualizar(conFotos)
            trasladosConFotos.forEach { db.trasladoDao().actualizar(it) }
        }
        subidas.keys.forEach { fotos.borrarLocal(it) }
        return conFotos
    }

    private suspend fun bajarJornadas() {
        val usuario = usuarioId ?: return
        val clave = CLAVE_DESDE + usuario
        val respuesta = api().jornadas(prefs.getLong(clave, 0L))
        db.withTransaction {
            for (dto in respuesta.jornadas) {
                val local = db.jornadaDao().obtenerPorUuid(dto.uuid)
                if (ReglasSincronizacion.aplicarVersionDelServidor(local)) guardarDelServidor(dto, local?.id ?: 0L)
            }
        }
        prefs.edit().putLong(clave, respuesta.ahora).apply()
    }

    /** Guarda la versión del servidor con el id local [idLocal] (0 si la jornada es nueva en el teléfono). */
    private suspend fun guardarDelServidor(dto: JornadaDto, idLocal: Long) {
        val id = if (idLocal == 0L) {
            db.jornadaDao().insertar(dto.aEntidad(0))
        } else {
            db.jornadaDao().actualizar(dto.aEntidad(idLocal))
            idLocal
        }
        // Los traslados conservan su id local, que es el que usan las pantallas
        val idsLocales = db.trasladoDao().obtenerPorJornada(id).associate { it.uuid to it.id }
        db.trasladoDao().eliminarPorJornada(id)
        db.trasladoDao().insertarTodos(dto.traslados.map { it.aEntidad(id, idsLocales[it.uuid] ?: 0L) })
    }
}
