package com.teqmed.teqruta.data.remote

import com.teqmed.teqruta.data.local.entity.Destino
import com.teqmed.teqruta.data.local.entity.Opcion
import com.teqmed.teqruta.data.local.entity.TarifaCombustible
import com.teqmed.teqruta.data.local.entity.Tramo
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.data.local.entity.Vehiculo
import com.teqmed.teqruta.domain.model.EstadoJornada
import com.teqmed.teqruta.domain.model.MarcaTraslado
import com.teqmed.teqruta.domain.model.MotivoDesvio
import com.teqmed.teqruta.domain.model.Rol
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints de la API Flask (carpeta `server/`). La app lee y escribe sus datos solo a través de
 * ellos. Los nombres de campo coinciden con las clases de data/local/entity.
 */
interface TeqRutaApi {

    /** Devuelve el usuario y el token de su sesión si el correo y la contraseña son correctos; 401 o 403 si no. */
    @POST("login")
    suspend fun login(@Body credenciales: CredencialesDto): SesionDto

    /** Crea una cuenta de técnico que queda pendiente de aprobación del administrador. */
    @POST("registro")
    suspend fun registrar(@Body registro: RegistroDto): MensajeDto

    /** Pide un código para cambiar la contraseña; el servidor lo envía al correo. */
    @POST("recuperar")
    suspend fun pedirCodigo(@Body correo: CorreoDto): MensajeDto

    @POST("recuperar/confirmar")
    suspend fun cambiarConCodigo(@Body cambio: CambioConCodigoDto): MensajeDto

    /** Cambia el nombre, el correo o la contraseña del usuario de la sesión. */
    @PUT("perfil")
    suspend fun modificarPerfil(@Body perfil: PerfilDto): Usuario

    /** Cierra la sesión en el servidor: el token deja de servir. */
    @POST("logout")
    suspend fun logout()

    @GET("catalogos")
    suspend fun catalogos(): CatalogosDto

    @POST("destinos")
    suspend fun guardarDestino(@Body destino: Destino): Destino

    @POST("vehiculos")
    suspend fun guardarVehiculo(@Body vehiculo: Vehiculo): Vehiculo

    @POST("usuarios")
    suspend fun guardarUsuario(@Body usuario: UsuarioEnvioDto): Usuario

    /** Crea el tramo o, si ya existe para ese par, una nueva versión. */
    @POST("tramos")
    suspend fun guardarTramo(@Body tramo: Tramo): Tramo

    @POST("tarifas")
    suspend fun registrarTarifa(@Body tarifa: TarifaCombustible): TarifaCombustible

    /** Sube una foto JPEG del odómetro; devuelve el nombre con que quedó en el servidor. */
    @POST("fotos")
    suspend fun subirFoto(@Body foto: RequestBody): FotoDto

    @GET("fotos/{nombre}")
    suspend fun foto(@Path("nombre") nombre: String): ResponseBody

    @GET("vehiculos/{id}/ultimo-km")
    suspend fun ultimoKm(@Path("id") vehiculoId: Long): UltimoKmDto

    /** Jornadas que el usuario de la sesión puede ver, modificadas después de [desde] (milisegundos). */
    @GET("jornadas")
    suspend fun jornadas(@Query("desde") desde: Long = 0): JornadasDto

    /** Crea o actualiza la jornada con sus traslados; el servidor recalcula los costos. */
    @PUT("jornadas/{uuid}")
    suspend fun subirJornada(@Path("uuid") uuid: String, @Body jornada: JornadaDto): JornadaDto
}

data class CredencialesDto(val email: String, val password: String)

data class SesionDto(val usuario: Usuario, val token: String)

data class MensajeDto(val mensaje: String)

data class RegistroDto(val nombre: String, val email: String, val password: String)

data class CorreoDto(val email: String)

data class CambioConCodigoDto(val email: String, val codigo: String, val password: String)

/** [passwordNueva] null conserva la contraseña actual. */
data class PerfilDto(val nombre: String, val email: String, val passwordActual: String, val passwordNueva: String?)

/** Usuario que envía el administrador: lleva la contraseña y el servidor genera su hash. */
data class UsuarioEnvioDto(
    val id: Long,
    val nombre: String,
    val email: String,
    val password: String,
    val rol: Rol,
    val jefeId: Long?,
    val activo: Boolean
) {
    companion object {
        fun de(u: Usuario, password: String) = UsuarioEnvioDto(u.id, u.nombre, u.email, password, u.rol, u.jefeId, u.activo)
    }
}

data class UltimoKmDto(val kmFinal: Int?)

data class FotoDto(val nombre: String)

data class CatalogosDto(
    val usuarios: List<Usuario>,
    val vehiculos: List<Vehiculo>,
    val destinos: List<Destino>,
    val tramos: List<Tramo>,
    val tarifas: List<TarifaCombustible>,
    /** Opciones de las listas desplegables. */
    val opciones: List<Opcion> = emptyList()
)

data class JornadasDto(
    /** Hora del servidor al responder: la próxima descarga pide solo lo posterior. */
    val ahora: Long,
    val jornadas: List<JornadaDto>
)

/** Jornada con sus traslados. El servidor asigna los ids; el uuid lo genera la app al crearla. */
data class JornadaDto(
    val id: Long,
    val uuid: String,
    val tecnicoId: Long,
    val vehiculoId: Long,
    val inicio: Long,
    val fin: Long?,
    val kmInicial: Int,
    val kmFinal: Int?,
    val fotoInicioUri: String?,
    val fotoCierreUri: String?,
    val latInicio: Double?,
    val lonInicio: Double?,
    val estado: EstadoJornada,
    val comentarioJefe: String?,
    val validacionAutomatica: Boolean,
    val actualizadoEn: Long?,
    val traslados: List<TrasladoDto>
)

data class TrasladoDto(
    val id: Long,
    val uuid: String,
    val orden: Int,
    val origenId: Long,
    val destinoId: Long,
    val tramoId: Long?,
    val horaSalida: Long,
    val horaLlegada: Long?,
    val kmInicio: Int,
    val kmFin: Int?,
    val latSalida: Double?,
    val lonSalida: Double?,
    val latLlegada: Double?,
    val lonLlegada: Double?,
    val fotoUri: String?,
    val kmOficialUsado: Double?,
    val peajeUsado: Int?,
    val precioLitroUsado: Double?,
    val rendimientoUsado: Double?,
    val costo: Double?,
    val desviacionPct: Double?,
    val marca: MarcaTraslado?,
    val motivoTipo: MotivoDesvio?,
    val motivoDetalle: String?
)
