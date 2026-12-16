package com.teqmed.teqruta.ui.cuenta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.data.repository.CuentaRepository
import com.teqmed.teqruta.domain.validation.CampoCuenta
import com.teqmed.teqruta.domain.validation.ValidacionCuenta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CuentaFormState(
    val valores: Map<CampoCuenta, String> = emptyMap(),
    val errores: Map<CampoCuenta, String> = emptyMap(),
    val cargando: Boolean = false,
    val errorGeneral: String? = null,
    /** Mensaje de éxito que devolvió el servidor. */
    val mensaje: String? = null,
    /** El formulario terminó su trabajo (cuenta creada, contraseña cambiada, perfil guardado). */
    val terminado: Boolean = false,
    /** Recuperar contraseña tiene dos pasos: pedir el código y cambiar la contraseña con él. */
    val paso: Int = 1
) {
    fun valor(campo: CampoCuenta): String = valores[campo].orEmpty()
}

/**
 * Comportamiento común de los formularios de cuenta: guardar lo escrito, validar y enviar.
 * Cada formulario hereda y define solo [validar] y [enviar].
 */
abstract class FormularioCuentaViewModel(inicial: Map<CampoCuenta, String> = emptyMap()) : ViewModel() {

    protected val _estado = MutableStateFlow(CuentaFormState(valores = inicial))
    val estado: StateFlow<CuentaFormState> = _estado.asStateFlow()

    /** Errores de cada campo; vacío si se puede enviar. */
    protected abstract fun validar(s: CuentaFormState): Map<CampoCuenta, String>

    /** Envía el formulario y devuelve el mensaje de éxito. */
    protected abstract suspend fun enviar(s: CuentaFormState): Result<String>

    protected open fun alTerminar(mensaje: String) {
        _estado.update { it.copy(cargando = false, mensaje = mensaje, terminado = true) }
    }

    fun onCambio(campo: CampoCuenta, valor: String) {
        _estado.update { it.copy(valores = it.valores + (campo to valor), errores = it.errores - campo, errorGeneral = null) }
    }

    fun onEnviar() {
        val actual = _estado.value
        if (actual.cargando) return
        val errores = validar(actual)
        _estado.update { it.copy(errores = errores, mensaje = null) }
        if (errores.isNotEmpty()) return
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, errorGeneral = null) }
            enviar(actual)
                .onSuccess { alTerminar(it) }
                .onFailure { e -> _estado.update { it.copy(cargando = false, errorGeneral = e.message) } }
        }
    }
}

/** Crear una cuenta de técnico (queda pendiente de aprobación del administrador). */
class RegistroViewModel(private val cuenta: CuentaRepository) : FormularioCuentaViewModel() {

    override fun validar(s: CuentaFormState) = ValidacionCuenta.registro(
        s.valor(CampoCuenta.NOMBRE), s.valor(CampoCuenta.EMAIL), s.valor(CampoCuenta.PASSWORD), s.valor(CampoCuenta.CONFIRMAR)
    )

    override suspend fun enviar(s: CuentaFormState) =
        cuenta.registrar(s.valor(CampoCuenta.NOMBRE), s.valor(CampoCuenta.EMAIL), s.valor(CampoCuenta.PASSWORD))
}

/** Recuperar la contraseña: paso 1 pide el código al correo, paso 2 cambia la contraseña con él. */
class RecuperarViewModel(private val cuenta: CuentaRepository) : FormularioCuentaViewModel() {

    override fun validar(s: CuentaFormState) =
        if (s.paso == 1) {
            ValidacionCuenta.pedirCodigo(s.valor(CampoCuenta.EMAIL))
        } else {
            ValidacionCuenta.cambiarConCodigo(
                s.valor(CampoCuenta.CODIGO), s.valor(CampoCuenta.PASSWORD), s.valor(CampoCuenta.CONFIRMAR)
            )
        }

    override suspend fun enviar(s: CuentaFormState) =
        if (s.paso == 1) {
            cuenta.pedirCodigo(s.valor(CampoCuenta.EMAIL))
        } else {
            cuenta.cambiarConCodigo(s.valor(CampoCuenta.EMAIL), s.valor(CampoCuenta.CODIGO), s.valor(CampoCuenta.PASSWORD))
        }

    override fun alTerminar(mensaje: String) {
        if (_estado.value.paso == 1) {
            _estado.update { it.copy(cargando = false, mensaje = mensaje, paso = 2) }
        } else {
            super.alTerminar(mensaje)
        }
    }

    /** Volver al paso 1, por ejemplo para pedir otro código o corregir el correo. */
    fun onPedirOtroCodigo() {
        _estado.update { it.copy(paso = 1, mensaje = null, errorGeneral = null, errores = emptyMap()) }
    }
}

/** Modificar el perfil propio. [alActualizar] avisa a la sesión el nuevo nombre o correo. */
class PerfilViewModel(
    usuario: Usuario,
    private val cuenta: CuentaRepository,
    private val alActualizar: (Usuario) -> Unit
) : FormularioCuentaViewModel(mapOf(CampoCuenta.NOMBRE to usuario.nombre, CampoCuenta.EMAIL to usuario.email)) {

    override fun validar(s: CuentaFormState) = ValidacionCuenta.perfil(
        s.valor(CampoCuenta.NOMBRE), s.valor(CampoCuenta.EMAIL), s.valor(CampoCuenta.PASSWORD_ACTUAL),
        s.valor(CampoCuenta.PASSWORD), s.valor(CampoCuenta.CONFIRMAR)
    )

    override suspend fun enviar(s: CuentaFormState) = cuenta.modificarPerfil(
        s.valor(CampoCuenta.NOMBRE), s.valor(CampoCuenta.EMAIL), s.valor(CampoCuenta.PASSWORD_ACTUAL), s.valor(CampoCuenta.PASSWORD)
    ).map {
        alActualizar(it)
        "Perfil actualizado"
    }

    override fun alTerminar(mensaje: String) {
        // Se limpian las contraseñas para que no queden en memoria ni en pantalla
        _estado.update {
            it.copy(
                cargando = false, mensaje = mensaje,
                valores = it.valores - CampoCuenta.PASSWORD_ACTUAL - CampoCuenta.PASSWORD - CampoCuenta.CONFIRMAR
            )
        }
    }
}
