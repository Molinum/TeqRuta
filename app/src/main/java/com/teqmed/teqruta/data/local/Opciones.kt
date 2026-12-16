package com.teqmed.teqruta.data.local

import com.teqmed.teqruta.data.local.entity.Opcion
import com.teqmed.teqruta.domain.combustible.TipoCombustible
import com.teqmed.teqruta.domain.model.MotivoDesvio
import com.teqmed.teqruta.domain.model.Rol
import com.teqmed.teqruta.domain.model.TipoDestino
import com.teqmed.teqruta.domain.model.TipoVehiculo

/**
 * Opciones de las listas desplegables tal como las entrega la API: qué valores se ofrecen, en qué
 * orden y con qué texto. Los enums de Kotlin siguen siendo los que usa la lógica (por ejemplo,
 * SEDE o DIESEL); aquí solo se decide qué se muestra en cada lista.
 */
class Opciones(private val todas: List<Opcion>) {

    /** Valores de [E] que ofrece el servidor, en su orden. */
    inline fun <reified E : Enum<E>> de(): List<E> = codigosDe(grupoDe(enumValues<E>().first()))
        .mapNotNull { codigo -> enumValues<E>().find { it.name == codigo } }

    /** Texto que el servidor definió para [valor]. */
    fun etiqueta(valor: Enum<*>): String =
        todas.find { it.grupo == grupoDe(valor) && it.codigo == valor.name }?.etiqueta ?: valor.name

    fun codigosDe(grupo: String): List<String> = todas.filter { it.grupo == grupo }.sortedBy { it.orden }.map { it.codigo }

    companion object {
        /** Grupo de la tabla opciones del servidor que corresponde a cada enum. */
        fun grupoDe(valor: Enum<*>): String = when (valor) {
            is Rol -> "ROL"
            is TipoDestino -> "TIPO_DESTINO"
            is TipoVehiculo -> "TIPO_VEHICULO"
            is TipoCombustible -> "COMBUSTIBLE"
            is MotivoDesvio -> "MOTIVO_DESVIO"
            else -> throw IllegalArgumentException("Sin lista de opciones: ${valor::class.simpleName}")
        }
    }
}
