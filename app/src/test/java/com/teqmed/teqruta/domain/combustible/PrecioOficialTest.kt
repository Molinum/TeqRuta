package com.teqmed.teqruta.domain.combustible

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrecioOficialTest {

    private val desde = "2026-10-01"

    private fun estacion(region: String, vararg precios: Pair<String, LecturaPrecio>) =
        EstacionPrecios(region, precios.toMap())

    private fun lectura(precio: Double, fecha: String = "2026-11-20") = LecturaPrecio(precio, fecha)

    private fun precioDe(tipo: TipoCombustible, estaciones: List<EstacionPrecios>) =
        calcularPreciosOficiales(estaciones, desdeFecha = desde).firstOrNull { it.tipo == tipo }

    @Test
    fun `usa la mediana y no el promedio, para que un precio atipico no la arrastre`() {
        val estaciones = listOf(1500.0, 1520.0, 1540.0, 9000.0, 1510.0)
            .map { estacion(REGION_BIOBIO, "93" to lectura(it)) }

        assertEquals(1520.0, precioDe(TipoCombustible.BENCINA_93, estaciones)!!.precioLitro, 0.0)
    }

    @Test
    fun `con cantidad par de estaciones promedia las dos del medio`() {
        val estaciones = listOf(1500.0, 1600.0).map { estacion(REGION_BIOBIO, "DI" to lectura(it)) }

        val diesel = precioDe(TipoCombustible.DIESEL, estaciones)!!

        assertEquals(1550.0, diesel.precioLitro, 0.0)
        assertEquals(2, diesel.estaciones)
    }

    @Test
    fun `ignora las estaciones de otras regiones`() {
        val estaciones = listOf(
            estacion(REGION_BIOBIO, "93" to lectura(1500.0)),
            estacion("13", "93" to lectura(2000.0))
        )

        val precio = precioDe(TipoCombustible.BENCINA_93, estaciones)!!

        assertEquals(1500.0, precio.precioLitro, 0.0)
        assertEquals(1, precio.estaciones)
    }

    @Test
    fun `ignora los precios que no se actualizan desde antes de la fecha limite`() {
        val estaciones = listOf(
            estacion(REGION_BIOBIO, "95" to lectura(1600.0, fecha = "2026-11-20")),
            estacion(REGION_BIOBIO, "95" to lectura(900.0, fecha = "2021-02-04"))
        )

        val precio = precioDe(TipoCombustible.BENCINA_95, estaciones)!!

        assertEquals(1600.0, precio.precioLitro, 0.0)
        assertEquals(1, precio.estaciones)
    }

    @Test
    fun `una estacion con precio asistido y de autoservicio cuenta una sola vez`() {
        val estaciones = listOf(
            estacion(REGION_BIOBIO, "93" to lectura(1560.0), "A93" to lectura(1540.0)),
            estacion(REGION_BIOBIO, "93" to lectura(1600.0))
        )

        val precio = precioDe(TipoCombustible.BENCINA_93, estaciones)!!

        assertEquals(2, precio.estaciones)
        assertEquals(1570.0, precio.precioLitro, 0.0) // mediana de 1540 y 1600
    }

    @Test
    fun `descarta precios en cero o negativos`() {
        val estaciones = listOf(
            estacion(REGION_BIOBIO, "97" to lectura(0.0)),
            estacion(REGION_BIOBIO, "97" to lectura(-5.0)),
            estacion(REGION_BIOBIO, "97" to lectura(1650.0))
        )

        assertEquals(1, precioDe(TipoCombustible.BENCINA_97, estaciones)!!.estaciones)
    }

    @Test
    fun `un combustible sin lecturas vigentes no aparece en el resultado`() {
        val estaciones = listOf(estacion(REGION_BIOBIO, "93" to lectura(1500.0)))

        assertNull(precioDe(TipoCombustible.DIESEL, estaciones))
    }

    @Test
    fun `una estacion sin precios no rompe el calculo`() {
        val estaciones = listOf(
            estacion(REGION_BIOBIO),
            estacion(REGION_BIOBIO, "93" to lectura(1500.0))
        )

        assertEquals(1500.0, precioDe(TipoCombustible.BENCINA_93, estaciones)!!.precioLitro, 0.0)
    }

    @Test
    fun `sin estaciones el resultado es vacio`() {
        assertEquals(emptyList<PrecioOficial>(), calcularPreciosOficiales(emptyList(), desdeFecha = desde))
    }
}
