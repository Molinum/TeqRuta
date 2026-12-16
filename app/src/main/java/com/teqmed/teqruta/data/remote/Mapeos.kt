package com.teqmed.teqruta.data.remote

import com.teqmed.teqruta.data.local.entity.Jornada
import com.teqmed.teqruta.data.local.entity.Traslado

fun Jornada.aDto(traslados: List<Traslado>) = JornadaDto(
    id = id, uuid = uuid, tecnicoId = tecnicoId, vehiculoId = vehiculoId, inicio = inicio, fin = fin,
    kmInicial = kmInicial, kmFinal = kmFinal, fotoInicioUri = fotoInicioUri, fotoCierreUri = fotoCierreUri,
    latInicio = latInicio, lonInicio = lonInicio, estado = estado, comentarioJefe = comentarioJefe,
    validacionAutomatica = validacionAutomatica, actualizadoEn = actualizadoEn,
    traslados = traslados.map { it.aDto() }
)

fun Traslado.aDto() = TrasladoDto(
    id = id, uuid = uuid, orden = orden, origenId = origenId, destinoId = destinoId, tramoId = tramoId,
    horaSalida = horaSalida, horaLlegada = horaLlegada, kmInicio = kmInicio, kmFin = kmFin,
    latSalida = latSalida, lonSalida = lonSalida, latLlegada = latLlegada, lonLlegada = lonLlegada,
    fotoUri = fotoUri, kmOficialUsado = kmOficialUsado, peajeUsado = peajeUsado,
    precioLitroUsado = precioLitroUsado, rendimientoUsado = rendimientoUsado, costo = costo,
    desviacionPct = desviacionPct, marca = marca, motivoTipo = motivoTipo, motivoDetalle = motivoDetalle
)

/** [idLocal] es el id de la jornada en el teléfono, o 0 para que Room asigne uno. */
fun JornadaDto.aEntidad(idLocal: Long) = Jornada(
    id = idLocal, uuid = uuid, tecnicoId = tecnicoId, vehiculoId = vehiculoId, inicio = inicio, fin = fin,
    kmInicial = kmInicial, kmFinal = kmFinal, fotoInicioUri = fotoInicioUri, fotoCierreUri = fotoCierreUri,
    latInicio = latInicio, lonInicio = lonInicio, estado = estado, comentarioJefe = comentarioJefe,
    validacionAutomatica = validacionAutomatica,
    actualizadoEn = actualizadoEn ?: System.currentTimeMillis(),
    pendienteSync = false
)

/** Los ids del servidor no se usan en el teléfono: los traslados se reconocen por su uuid. */
fun TrasladoDto.aEntidad(jornadaId: Long, idLocal: Long) = Traslado(
    id = idLocal, uuid = uuid, jornadaId = jornadaId, orden = orden, origenId = origenId, destinoId = destinoId,
    tramoId = tramoId, horaSalida = horaSalida, horaLlegada = horaLlegada, kmInicio = kmInicio,
    kmFin = kmFin, latSalida = latSalida, lonSalida = lonSalida, latLlegada = latLlegada,
    lonLlegada = lonLlegada, fotoUri = fotoUri, kmOficialUsado = kmOficialUsado, peajeUsado = peajeUsado,
    precioLitroUsado = precioLitroUsado, rendimientoUsado = rendimientoUsado, costo = costo,
    desviacionPct = desviacionPct, marca = marca, motivoTipo = motivoTipo, motivoDetalle = motivoDetalle
)
