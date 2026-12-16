package com.teqmed.teqruta.data.sync

import com.teqmed.teqruta.data.local.entity.Jornada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasSincronizacionTest {

    private val jornada = Jornada(
        id = 1, tecnicoId = 1, vehiculoId = 1, inicio = 0, kmInicial = 1000,
        actualizadoEn = 5_000, pendienteSync = false
    )

    @Test
    fun `el servidor no pisa un cambio hecho sin conexion que aun no se envia`() {
        // Una jornada nueva en el teléfono o ya enviada se reemplaza por la del servidor
        assertTrue(ReglasSincronizacion.aplicarVersionDelServidor(null))
        assertTrue(ReglasSincronizacion.aplicarVersionDelServidor(jornada))
        // Con cambios pendientes, manda el teléfono hasta que logre enviarlos
        assertFalse(ReglasSincronizacion.aplicarVersionDelServidor(jornada.copy(pendienteSync = true)))
    }

    @Test
    fun `una jornada modificada mientras se enviaba sigue pendiente`() {
        assertTrue(ReglasSincronizacion.quedaSincronizada(jornada, jornada))
        // El técnico registró otra salida mientras viajaba la versión anterior
        assertFalse(ReglasSincronizacion.quedaSincronizada(jornada, jornada.copy(actualizadoEn = 6_000)))
        assertFalse(ReglasSincronizacion.quedaSincronizada(jornada, null))
    }

    @Test
    fun `solo las fotos con ruta del telefono faltan por subir`() {
        assertTrue(ReglasSincronizacion.esFotoLocal("/data/user/0/cl.teqmed.teqruta/files/fotos/odometro_1.jpg"))
        assertFalse(ReglasSincronizacion.esFotoLocal("0123456789abcdef0123456789abcdef.jpg"))
        assertFalse(ReglasSincronizacion.esFotoLocal(null))
        assertEquals(false, ReglasSincronizacion.esFotoLocal(""))
    }
}
