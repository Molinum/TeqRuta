package com.teqmed.teqruta.data.sync

import com.teqmed.teqruta.data.local.entity.Jornada

/**
 * Decisiones de la sincronización, separadas de Room y de la red para poder probarlas solas.
 *
 * Regla general: el servidor es la versión oficial, pero nunca se pisa un cambio que el técnico
 * hizo sin conexión y que todavía no se ha enviado.
 */
object ReglasSincronizacion {

    /** ¿Se guarda en el teléfono la versión de una jornada que llegó del servidor? */
    fun aplicarVersionDelServidor(local: Jornada?): Boolean = local == null || !local.pendienteSync

    /**
     * Después de enviar una jornada, ¿queda al día? Solo si nadie la modificó en el teléfono
     * mientras viajaba al servidor; si cambió, sigue pendiente y se envía de nuevo.
     */
    fun quedaSincronizada(enviada: Jornada, actual: Jornada?): Boolean =
        actual != null && actual.actualizadoEn == enviada.actualizadoEn

    /** Una foto que aún está en el teléfono se guarda con su ruta; una ya subida, con el nombre del servidor. */
    fun esFotoLocal(uri: String?): Boolean = uri != null && uri.startsWith("/")
}
