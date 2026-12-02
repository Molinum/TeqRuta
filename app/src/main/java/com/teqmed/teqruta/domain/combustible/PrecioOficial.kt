package com.teqmed.teqruta.domain.combustible

import kotlin.math.roundToLong

/** Código de la región del Biobío en la API de la CNE. */
const val REGION_BIOBIO = "08"

/** Combustibles que se muestran; [codigos] incluye la variante de autoservicio ("A93") de cada uno. */
enum class TipoCombustible(val etiqueta: String, val codigos: Set<String>) {
    BENCINA_93("Bencina 93", setOf("93", "A93")),
    BENCINA_95("Bencina 95", setOf("95", "A95")),
    BENCINA_97("Bencina 97", setOf("97", "A97")),
    DIESEL("Diésel", setOf("DI", "ADI"))
}

/** Precio informado por una estación para un código de combustible. [fecha] va en formato aaaa-mm-dd. */
data class LecturaPrecio(val precio: Double, val fecha: String)

data class EstacionPrecios(val codigoRegion: String, val precios: Map<String, LecturaPrecio>)

/** Precio oficial representativo de un combustible: la mediana de las estaciones de la región. */
data class PrecioOficial(val tipo: TipoCombustible, val precioLitro: Double, val estaciones: Int)

/**
 * Calcula el precio oficial de cada combustible en [region] usando la mediana, que no se deja
 * arrastrar por precios atípicos. Se ignoran las lecturas anteriores a [desdeFecha] (aaaa-mm-dd),
 * porque hay estaciones que no actualizan su precio hace años, y los precios que no sean positivos.
 * Los combustibles sin ninguna lectura vigente no aparecen en el resultado.
 */
fun calcularPreciosOficiales(
    estaciones: List<EstacionPrecios>,
    region: String = REGION_BIOBIO,
    desdeFecha: String
): List<PrecioOficial> {
    val delaRegion = estaciones.filter { it.codigoRegion == region }
    return TipoCombustible.entries.mapNotNull { tipo ->
        val precios = delaRegion.mapNotNull { estacion ->
            estacion.precios
                .filterKeys { it in tipo.codigos }
                .values
                .filter { it.precio > 0 && it.fecha >= desdeFecha }
                // Una estación que informa el precio asistido y el de autoservicio cuenta una sola vez
                .minOfOrNull { it.precio }
        }
        mediana(precios)?.let { PrecioOficial(tipo, it.roundToLong().toDouble(), precios.size) }
    }
}

private fun mediana(valores: List<Double>): Double? {
    if (valores.isEmpty()) return null
    val ordenados = valores.sorted()
    val medio = ordenados.size / 2
    return if (ordenados.size % 2 == 1) ordenados[medio] else (ordenados[medio - 1] + ordenados[medio]) / 2
}
