package com.teqmed.teqruta.data.repository

import android.content.SharedPreferences
import com.teqmed.teqruta.data.local.dao.UsuarioDao
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.data.remote.CredencialesDto
import com.teqmed.teqruta.data.remote.TeqRutaApi
import com.teqmed.teqruta.data.remote.mensajeDeError
import com.teqmed.teqruta.data.sync.Sincronizador
import retrofit2.HttpException
import kotlin.coroutines.cancellation.CancellationException

sealed interface ResultadoLogin {
    data class Exito(val usuario: Usuario) : ResultadoLogin
    data object CredencialesInvalidas : ResultadoLogin
    data object UsuarioInactivo : ResultadoLogin
    data class SinConexion(val mensaje: String) : ResultadoLogin
}

/**
 * Sesión del usuario. El login necesita conexión (la contraseña la valida el servidor); después
 * la sesión queda guardada en el teléfono, así la app abre directo aunque no haya red.
 */
class AuthRepository(
    private val api: () -> TeqRutaApi,
    private val usuarios: UsuarioDao,
    private val sincronizador: Sincronizador,
    private val prefs: SharedPreferences
) {
    private companion object {
        const val CLAVE_USUARIO = "sesion_usuario_id"
    }

    suspend fun login(email: String, password: String): ResultadoLogin = try {
        val usuario = api().login(CredencialesDto(email.trim().lowercase(), password))
        prefs.edit().putLong(CLAVE_USUARIO, usuario.id).apply()
        sincronizador.usuarioId = usuario.id
        // Primera sincronización antes de entrar, para que las pantallas ya tengan datos
        sincronizador.sincronizar()
        ResultadoLogin.Exito(usuario)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        when (e.code()) {
            // Mismo mensaje si el correo no existe o la contraseña no coincide (RF-AUT-01)
            401 -> ResultadoLogin.CredencialesInvalidas
            403 -> ResultadoLogin.UsuarioInactivo
            else -> ResultadoLogin.SinConexion(mensajeDeError(e))
        }
    } catch (e: Exception) {
        ResultadoLogin.SinConexion(mensajeDeError(e))
    }

    /** Usuario de la sesión guardada, leído de la base local; null si no hay sesión. */
    suspend fun restaurarSesion(): Usuario? {
        val id = prefs.getLong(CLAVE_USUARIO, 0L).takeIf { it != 0L } ?: return null
        val usuario = usuarios.obtenerPorId(id)?.takeIf { it.activo } ?: return null
        sincronizador.usuarioId = usuario.id
        sincronizador.solicitar()
        return usuario
    }

    /** Intenta enviar lo pendiente antes de salir; lo que no se pueda enviar queda guardado. */
    suspend fun cerrarSesion() {
        prefs.edit().remove(CLAVE_USUARIO).apply()
        sincronizador.sincronizar()
        sincronizador.limpiarAlCerrarSesion()
    }
}
