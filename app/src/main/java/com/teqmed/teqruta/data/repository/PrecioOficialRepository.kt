package com.teqmed.teqruta.data.repository

import com.teqmed.teqruta.data.remote.cne.CneApi
import com.teqmed.teqruta.data.remote.cne.CneEstacion
import com.teqmed.teqruta.domain.combustible.EstacionPrecios
import com.teqmed.teqruta.domain.combustible.LecturaPrecio
import com.teqmed.teqruta.domain.combustible.PrecioOficial
import com.teqmed.teqruta.domain.combustible.calcularPreciosOficiales
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Precio oficial de los combustibles según la API de la CNE (RF-EFT-02).
 *
 * La lista de estaciones es grande y cambia poco, así que se descarga una sola vez y el resultado
 * se guarda en memoria durante [vigenciaMs]; el token de sesión también se reutiliza. Nada se
 * escribe en el teléfono ni en el servidor propio: es solo un dato de referencia.
 */
class PrecioOficialRepository(
    private val api: () -> CneApi,
    private val email: String,
    private val password: String,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val vigenciaMs: Long = TimeUnit.HOURS.toMillis(1),
    private val diasDeAntiguedadMaxima: Int = 60
) {
    private val mutex = Mutex()
    private var token: String? = null
    private var guardado: List<PrecioOficial>? = null
    private var guardadoEn = 0L

    suspend fun obtener(forzar: Boolean = false): Result<List<PrecioOficial>> = mutex.withLock {
        val enMemoria = guardado
        if (!forzar && enMemoria != null && ahora() - guardadoEn < vigenciaMs) {
            return@withLock Result.success(enMemoria)
        }
        if (email.isBlank() || password.isBlank()) {
            return@withLock Result.failure(
                IllegalStateException("Faltan las credenciales de la CNE (cne.email y cne.password en local.properties)")
            )
        }
        try {
            val estaciones = descargarReintentandoSiVencioElToken()
            val precios = calcularPreciosOficiales(
                estaciones.mapNotNull(::aEstacion),
                desdeFecha = fechaIso(ahora() - TimeUnit.DAYS.toMillis(diasDeAntiguedadMaxima.toLong()))
            )
            guardado = precios
            guardadoEn = ahora()
            Result.success(precios)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mensajeDeErrorCne(e), e))
        }
    }

    private suspend fun descargarReintentandoSiVencioElToken(): List<CneEstacion> = try {
        descargar()
    } catch (e: HttpException) {
        // Un token guardado puede haber vencido: se inicia sesión de nuevo una sola vez
        if (e.code() == 401 && token != null) {
            token = null
            descargar()
        } else {
            throw e
        }
    }

    private suspend fun descargar(): List<CneEstacion> {
        val actual = token ?: iniciarSesion().also { token = it }
        return api().estaciones("Bearer $actual")
    }

    private suspend fun iniciarSesion(): String =
        api().login(email.trim(), password).token?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("La CNE no entregó un token")

    private fun aEstacion(e: CneEstacion): EstacionPrecios? {
        val region = e.ubicacion?.codigoRegion ?: return null
        val precios = buildMap {
            e.precios.orEmpty().forEach { (codigo, p) ->
                val valor = p.precio?.toDoubleOrNull() ?: return@forEach
                put(codigo, LecturaPrecio(valor, p.fechaActualizacion.orEmpty()))
            }
        }
        return EstacionPrecios(region, precios)
    }

    private fun fechaIso(milis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(milis)

    private fun mensajeDeErrorCne(e: Exception): String = when (e) {
        is HttpException -> when (e.code()) {
            401, 403 -> "La CNE rechazó las credenciales"
            else -> "La CNE respondió con error (${e.code()})"
        }
        is IOException -> "Sin conexión con la CNE"
        else -> e.message ?: "No se pudo consultar la CNE"
    }
}
