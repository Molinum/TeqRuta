package com.teqmed.teqruta.ui.admin

import com.teqmed.teqruta.data.local.entity.TarifaCombustible
import com.teqmed.teqruta.data.local.entity.Vehiculo
import com.teqmed.teqruta.domain.combustible.PrecioOficial
import com.teqmed.teqruta.domain.combustible.TipoCombustible
import com.teqmed.teqruta.domain.model.TipoVehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumenCombustiblesTest {

    private val hoy = 1_000_000L

    private fun tarifa(id: Long, precio: Double, desde: Long, combustible: TipoCombustible) =
        TarifaCombustible(id = id, precioLitro = precio, vigenteDesde = desde, combustible = combustible)

    private fun vehiculo(combustible: TipoCombustible, activo: Boolean = true) =
        Vehiculo(patente = "AB1234", descripcion = "Camioneta", tipo = TipoVehiculo.EMPRESA,
            rendimientoKmL = 10.0, combustible = combustible, activo = activo)

    private fun resumenDe(resumen: List<ResumenCombustible>, tipo: TipoCombustible) = resumen.first { it.tipo == tipo }

    @Test
    fun cadaCombustibleTomaSuPropiaTarifaVigente() {
        val resumen = resumirCombustibles(
            tarifas = listOf(
                tarifa(1, 1000.0, hoy - 10, TipoCombustible.DIESEL),
                tarifa(2, 1300.0, hoy - 10, TipoCombustible.BENCINA_93)
            ),
            vehiculos = emptyList(),
            referencias = emptyList(),
            ahora = hoy
        )
        assertEquals(1000.0, resumenDe(resumen, TipoCombustible.DIESEL).vigente!!.precioLitro, 0.0)
        assertEquals(1300.0, resumenDe(resumen, TipoCombustible.BENCINA_93).vigente!!.precioLitro, 0.0)
        assertNull(resumenDe(resumen, TipoCombustible.BENCINA_97).vigente)
    }

    @Test
    fun unaTarifaProgramadaNoEsLaVigente() {
        val resumen = resumirCombustibles(
            tarifas = listOf(
                tarifa(1, 1000.0, hoy - 10, TipoCombustible.DIESEL),
                tarifa(2, 1100.0, hoy + 10, TipoCombustible.DIESEL)
            ),
            vehiculos = emptyList(),
            referencias = emptyList(),
            ahora = hoy
        )
        assertEquals(1L, resumenDe(resumen, TipoCombustible.DIESEL).vigente!!.id)
    }

    @Test
    fun cuentaSoloLosVehiculosActivosDeCadaCombustible() {
        val resumen = resumirCombustibles(
            tarifas = emptyList(),
            vehiculos = listOf(
                vehiculo(TipoCombustible.DIESEL),
                vehiculo(TipoCombustible.DIESEL),
                vehiculo(TipoCombustible.DIESEL, activo = false),
                vehiculo(TipoCombustible.BENCINA_93)
            ),
            referencias = emptyList(),
            ahora = hoy
        )
        assertEquals(2, resumenDe(resumen, TipoCombustible.DIESEL).vehiculos)
        assertEquals(1, resumenDe(resumen, TipoCombustible.BENCINA_93).vehiculos)
    }

    @Test
    fun laDiferenciaComparaLaTarifaConElPrecioDeReferencia() {
        val resumen = resumirCombustibles(
            tarifas = listOf(tarifa(1, 1100.0, hoy - 10, TipoCombustible.DIESEL)),
            vehiculos = emptyList(),
            referencias = listOf(PrecioOficial(TipoCombustible.DIESEL, 1000.0, estaciones = 40)),
            ahora = hoy
        )
        assertEquals(0.10, resumenDe(resumen, TipoCombustible.DIESEL).diferencia!!, 1e-9)
        assertNull(resumenDe(resumen, TipoCombustible.BENCINA_95).diferencia)
    }
}
