package com.teqmed.teqruta.data.repository

import com.teqmed.teqruta.data.remote.cne.CneApi
import com.teqmed.teqruta.data.remote.cne.CneEstacion
import com.teqmed.teqruta.data.remote.cne.CneLoginRespuesta
import com.teqmed.teqruta.data.remote.cne.CnePrecio
import com.teqmed.teqruta.data.remote.cne.CneUbicacion
import com.teqmed.teqruta.domain.combustible.TipoCombustible
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class PrecioOficialRepositoryTest {

    /** Doble de la API de la CNE que cuenta las llamadas y permite simular fallas. */
    private class CneFalsa : CneApi {
        var logins = 0
        var descargas = 0
        var tokenEntregado = "token-1"
        var tokensValidos = setOf("token-1")
        var falla: Exception? = null
        val estaciones = listOf(
            estacion("08", 1500.0),
            estacion("08", 1520.0),
            estacion("08", 1540.0),
            estacion("13", 2000.0)
        )

        override suspend fun login(email: String, password: String): CneLoginRespuesta {
            logins++
            falla?.let { throw it }
            return CneLoginRespuesta(tokenEntregado)
        }

        override suspend fun estaciones(autorizacion: String): List<CneEstacion> {
            descargas++
            falla?.let { throw it }
            if (autorizacion.removePrefix("Bearer ") !in tokensValidos) throw http(401)
            return estaciones
        }

        companion object {
            fun estacion(region: String, precio: Double) = CneEstacion(
                CneUbicacion(region),
                mapOf("93" to CnePrecio(precio.toString(), "2026-11-19"))
            )

            fun http(codigo: Int) =
                HttpException(Response.error<Any>(codigo, ResponseBody.create(null, "")))
        }
    }

    private val hoy = LocalDate.of(2026, 12, 2).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private var reloj = hoy
    private val api = CneFalsa()

    private fun repositorio(email: String = "a@b.cl", password: String = "clave") =
        PrecioOficialRepository({ api }, email, password, ahora = { reloj })

    @Test
    fun `calcula el precio oficial de la region con los datos de la API`() = runBlocking {
        val precios = repositorio().obtener().getOrThrow()

        val bencina = precios.single { it.tipo == TipoCombustible.BENCINA_93 }
        assertEquals(1520.0, bencina.precioLitro, 0.0)
        assertEquals(3, bencina.estaciones)
    }

    @Test
    fun `una segunda consulta reciente sale de memoria y no vuelve a llamar a la API`() = runBlocking {
        val repo = repositorio()

        repo.obtener()
        reloj += TimeUnit.MINUTES.toMillis(30)
        repo.obtener()

        assertEquals(1, api.logins)
        assertEquals(1, api.descargas)
    }

    @Test
    fun `vencida la memoria vuelve a descargar pero reutiliza el token`() = runBlocking {
        val repo = repositorio()

        repo.obtener()
        reloj += TimeUnit.HOURS.toMillis(2)
        repo.obtener()

        assertEquals(1, api.logins)
        assertEquals(2, api.descargas)
    }

    @Test
    fun `forzar la consulta ignora la memoria`() = runBlocking {
        val repo = repositorio()

        repo.obtener()
        repo.obtener(forzar = true)

        assertEquals(2, api.descargas)
    }

    @Test
    fun `si el token vencio inicia sesion de nuevo una sola vez y completa la consulta`() = runBlocking {
        val repo = repositorio()
        repo.obtener()
        api.tokensValidos = setOf("token-2")
        api.tokenEntregado = "token-2"

        val resultado = repo.obtener(forzar = true)

        assertTrue(resultado.isSuccess)
        assertEquals(2, api.logins)
    }

    @Test
    fun `sin credenciales falla sin llamar a la API`() = runBlocking {
        val resultado = repositorio(email = "", password = "").obtener()

        assertTrue(resultado.isFailure)
        assertEquals(0, api.logins)
        assertEquals(0, api.descargas)
    }

    @Test
    fun `credenciales rechazadas se informan con un mensaje claro`() = runBlocking {
        api.falla = CneFalsa.http(401)

        val resultado = repositorio().obtener()

        assertEquals("La CNE rechazó las credenciales", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `sin red informa que no hay conexion con la CNE`() = runBlocking {
        api.falla = IOException("sin red")

        val resultado = repositorio().obtener()

        assertEquals("Sin conexión con la CNE", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `un fallo no se guarda en memoria y la siguiente consulta lo intenta de nuevo`() = runBlocking {
        val repo = repositorio()
        api.falla = IOException("sin red")
        repo.obtener()
        api.falla = null

        val resultado = repo.obtener()

        assertTrue(resultado.isSuccess)
    }
}
