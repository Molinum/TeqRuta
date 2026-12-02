package com.teqmed.teqruta.data.remote.cne

import com.google.gson.annotations.SerializedName
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * API pública de la Comisión Nacional de Energía (https://apidocs.cne.cl), distinta del servidor
 * propio de TeqRuta. Se inicia sesión una vez para obtener un token y luego se envía como Bearer.
 */
interface CneApi {

    @FormUrlEncoded
    @POST("api/login")
    suspend fun login(
        @Field("email") email: String,
        @Field("password") password: String
    ): CneLoginRespuesta

    /** Todas las estaciones del país con sus precios (la API no permite filtrar por región). */
    @GET("api/v4/estaciones")
    suspend fun estaciones(@Header("Authorization") autorizacion: String): List<CneEstacion>
}

// Gson ignora la nulabilidad de Kotlin, por eso los campos que vienen de la red son nulables.

data class CneLoginRespuesta(val token: String?)

data class CneEstacion(
    val ubicacion: CneUbicacion?,
    /** Mapa código de combustible ("93", "A93", "DI"...) a su precio; falta en algunas estaciones. */
    val precios: Map<String, CnePrecio>?
)

data class CneUbicacion(
    @SerializedName("codigo_region") val codigoRegion: String?
)

data class CnePrecio(
    /** Viene como texto con decimales, por ejemplo "1557.000". */
    val precio: String?,
    @SerializedName("fecha_actualizacion") val fechaActualizacion: String?
)
