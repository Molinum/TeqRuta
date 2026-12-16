package com.teqmed.teqruta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.teqmed.teqruta.ui.components.ControlActualizacion
import com.teqmed.teqruta.ui.components.LocalActualizacion
import com.teqmed.teqruta.ui.components.LocalCargadorFotos
import com.teqmed.teqruta.ui.components.LocalOpciones
import com.teqmed.teqruta.data.local.Opciones
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.teqmed.teqruta.ui.SessionViewModel
import com.teqmed.teqruta.ui.ViewModelFactory
import com.teqmed.teqruta.ui.navigation.TeqRutaNavGraph
import com.teqmed.teqruta.ui.theme.TeqRutaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TeqRutaApp
        val factory = ViewModelFactory(app)
        val actualizacion = ControlActualizacion(
            app.sincronizador.estado, app.sincronizador.pendientes, app.sincronizador::sincronizarAhora
        )
        setContent {
            // Las listas desplegables muestran lo que entregó la API en la última sincronización
            val opciones by app.datos.observarOpciones().collectAsState(initial = Opciones(emptyList()))
            TeqRutaTheme {
                CompositionLocalProvider(
                    LocalActualizacion provides actualizacion,
                    LocalCargadorFotos provides app.fotoRepository::cargar,
                    LocalOpciones provides opciones
                ) {
                    val sesion: SessionViewModel = viewModel(factory = factory)
                    TeqRutaNavGraph(factory = factory, sesion = sesion)
                }
            }
        }
    }
}
