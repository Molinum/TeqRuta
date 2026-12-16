package com.teqmed.teqruta.data.repository

import com.teqmed.teqruta.data.local.dao.UsuarioDao
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.data.remote.CambioConCodigoDto
import com.teqmed.teqruta.data.remote.CorreoDto
import com.teqmed.teqruta.data.remote.PerfilDto
import com.teqmed.teqruta.data.remote.RegistroDto
import com.teqmed.teqruta.data.remote.TeqRutaApi

/**
 * Cuenta del propio usuario: registro, recuperación de contraseña y perfil. Necesitan conexión,
 * porque las contraseñas las valida y guarda solo el servidor. Cada operación devuelve el
 * mensaje para mostrar al usuario.
 */
class CuentaRepository(
    private val api: () -> TeqRutaApi,
    private val usuarios: UsuarioDao
) {
    suspend fun registrar(nombre: String, email: String, password: String): Result<String> = ejecutar {
        api().registrar(RegistroDto(nombre.trim(), email.trim().lowercase(), password)).mensaje
    }

    suspend fun pedirCodigo(email: String): Result<String> = ejecutar {
        api().pedirCodigo(CorreoDto(email.trim().lowercase())).mensaje
    }

    suspend fun cambiarConCodigo(email: String, codigo: String, password: String): Result<String> = ejecutar {
        api().cambiarConCodigo(CambioConCodigoDto(email.trim().lowercase(), codigo.trim(), password)).mensaje
    }

    /** Guarda el perfil en el servidor y actualiza la copia local del usuario. */
    suspend fun modificarPerfil(
        nombre: String,
        email: String,
        passwordActual: String,
        passwordNueva: String
    ): Result<Usuario> = ejecutar {
        val dto = PerfilDto(nombre.trim(), email.trim().lowercase(), passwordActual, passwordNueva.ifEmpty { null })
        api().modificarPerfil(dto).also { usuarios.upsertTodos(listOf(it)) }
    }
}
