package com.teqmed.teqruta.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.teqmed.teqruta.TeqRutaApp
import com.teqmed.teqruta.data.local.entity.Usuario
import com.teqmed.teqruta.domain.perfil.Perfil
import com.teqmed.teqruta.ui.cuenta.PerfilViewModel
import com.teqmed.teqruta.ui.cuenta.RecuperarViewModel
import com.teqmed.teqruta.ui.cuenta.RegistroViewModel
import com.teqmed.teqruta.ui.auth.LoginViewModel
import com.teqmed.teqruta.ui.admin.DestinosViewModel
import com.teqmed.teqruta.ui.admin.TarifaViewModel
import com.teqmed.teqruta.ui.admin.TramosViewModel
import com.teqmed.teqruta.ui.admin.UsuariosViewModel
import com.teqmed.teqruta.ui.admin.VehiculosViewModel
import com.teqmed.teqruta.ui.gerencia.GerenciaViewModel
import com.teqmed.teqruta.ui.jefe.JefeInicioViewModel
import com.teqmed.teqruta.ui.jornada.JornadaDetalleViewModel
import com.teqmed.teqruta.ui.tecnico.HistorialViewModel
import com.teqmed.teqruta.ui.tecnico.IniciarJornadaViewModel
import com.teqmed.teqruta.ui.tecnico.RegistrarLlegadaViewModel
import com.teqmed.teqruta.ui.tecnico.RegistrarSalidaViewModel
import com.teqmed.teqruta.ui.tecnico.TecnicoHomeViewModel

/**
 * Crea los ViewModels entregándoles los repositorios que necesitan.
 * Los ViewModels que trabajan con los datos de un usuario usan [conUsuario].
 */
class ViewModelFactory(
    private val app: TeqRutaApp,
    private val usuario: Usuario? = null,
    private val jornadaId: Long? = null
) : ViewModelProvider.Factory {

    fun conUsuario(usuario: Usuario) = ViewModelFactory(app, usuario, jornadaId)

    fun conJornada(id: Long) = ViewModelFactory(app, usuario, id)

    /** El perfil parte con los datos del usuario y avisa a la sesión cuando cambian. */
    fun perfil(usuario: Usuario, alActualizar: (Usuario) -> Unit) = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PerfilViewModel(usuario, app.cuentaRepository, alActualizar) as T
    }

    private fun usuario(): Long = requireNotNull(usuario) { "Este ViewModel requiere un usuario" }.id

    /** Perfil del usuario: decide qué jornadas ve y qué puede hacer con ellas. */
    private fun perfil(): Perfil = requireNotNull(usuario) { "Este ViewModel requiere un usuario" }
        .let { Perfil.de(it.rol, it.id) }

    private fun jornada(): Long = requireNotNull(jornadaId) { "Este ViewModel requiere una jornada" }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel: ViewModel = when (modelClass) {
            SessionViewModel::class.java -> SessionViewModel(app.authRepository)
            LoginViewModel::class.java -> LoginViewModel(app.authRepository)
            RegistroViewModel::class.java -> RegistroViewModel(app.cuentaRepository)
            RecuperarViewModel::class.java -> RecuperarViewModel(app.cuentaRepository)
            TecnicoHomeViewModel::class.java -> TecnicoHomeViewModel(
                usuario(), app.jornadaRepository, app.catalogoRepository, app.locationProvider
            )
            IniciarJornadaViewModel::class.java -> IniciarJornadaViewModel(
                usuario(), app.jornadaRepository, app.catalogoRepository, app.locationProvider
            )
            RegistrarSalidaViewModel::class.java -> RegistrarSalidaViewModel(
                usuario(), app.jornadaRepository, app.catalogoRepository, app.locationProvider
            )
            RegistrarLlegadaViewModel::class.java ->
                RegistrarLlegadaViewModel(usuario(), app.jornadaRepository, app.locationProvider)
            HistorialViewModel::class.java -> HistorialViewModel(perfil(), app.jornadaRepository)
            JornadaDetalleViewModel::class.java ->
                JornadaDetalleViewModel(perfil(), jornada(), app.jornadaRepository)
            JefeInicioViewModel::class.java -> JefeInicioViewModel(perfil(), app.jornadaRepository)
            GerenciaViewModel::class.java -> GerenciaViewModel(app.reporteRepository)
            DestinosViewModel::class.java -> DestinosViewModel(app.adminRepository)
            VehiculosViewModel::class.java -> VehiculosViewModel(app.adminRepository)
            TramosViewModel::class.java -> TramosViewModel(app.adminRepository)
            TarifaViewModel::class.java -> TarifaViewModel(app.adminRepository, app.precioOficialRepository)
            UsuariosViewModel::class.java -> UsuariosViewModel(usuario(), app.adminRepository)
            else -> throw IllegalArgumentException("ViewModel desconocido: ${modelClass.name}")
        }
        return viewModel as T
    }
}
