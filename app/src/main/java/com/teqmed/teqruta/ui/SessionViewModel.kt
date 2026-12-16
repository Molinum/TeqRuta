package com.teqmed.teqruta.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Usuario con sesión iniciada, compartido por todas las pantallas de la actividad. Al abrir la
 * app recupera la sesión guardada, para que el técnico pueda seguir trabajando sin conexión.
 */
class SessionViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _usuario = MutableStateFlow<Usuario?>(null)
    val usuario: StateFlow<Usuario?> = _usuario.asStateFlow()

    /** True mientras se busca la sesión guardada: el login aún no debe mostrarse. */
    private val _restaurando = MutableStateFlow(true)
    val restaurando: StateFlow<Boolean> = _restaurando.asStateFlow()

    init {
        viewModelScope.launch {
            _usuario.value = auth.restaurarSesion()
            _restaurando.value = false
        }
    }

    fun iniciarSesion(usuario: Usuario) {
        _usuario.value = usuario
    }

    /** Después de modificar el perfil, para que las pantallas muestren el nombre nuevo. */
    fun actualizarUsuario(usuario: Usuario) {
        _usuario.value = usuario
    }

    fun cerrarSesion() {
        _usuario.value = null
        viewModelScope.launch { auth.cerrarSesion() }
    }
}
