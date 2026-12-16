package com.teqmed.teqruta.ui.components

import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import com.teqmed.teqruta.data.sync.EstadoConexion
import com.teqmed.teqruta.data.remote.mensajeDeError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Acceso desde la interfaz al estado de la sincronización y a la acción de sincronizar. */
class ControlActualizacion(
    val estado: StateFlow<EstadoConexion>,
    /** Jornadas con cambios guardados en el teléfono que aún no llegan al servidor. */
    val pendientes: Flow<Int>,
    val actualizar: suspend () -> Result<Unit>
)

val LocalActualizacion = staticCompositionLocalOf<ControlActualizacion?> { null }

/**
 * Botón de la barra superior: sincroniza con el servidor. Gira mientras sincroniza, muestra una
 * nube tachada si la última sincronización falló (por ejemplo sin conexión) y un número con los
 * cambios guardados en el teléfono que faltan por enviar.
 */
@Composable
fun BotonActualizar() {
    val control = LocalActualizacion.current ?: return
    val estado by control.estado.collectAsState()
    val pendientes by control.pendientes.collectAsState(initial = 0)
    val alcance = rememberCoroutineScope()
    val contexto = LocalContext.current

    val giro by rememberInfiniteTransition(label = "actualizar").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "giro"
    )
    val cargando = estado is EstadoConexion.Cargando
    val conError = estado is EstadoConexion.Error

    IconButton(onClick = {
        alcance.launch {
            control.actualizar()
                .onSuccess { Toast.makeText(contexto, "Datos sincronizados", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(contexto, mensajeDeError(it), Toast.LENGTH_LONG).show() }
        }
    }) {
        BadgedBox(badge = { if (pendientes > 0) Badge { Text("$pendientes") } }) {
            Icon(
                if (conError) Icons.Outlined.CloudOff else Icons.Outlined.Refresh,
                contentDescription = if (pendientes > 0) "Sincronizar ($pendientes sin enviar)" else "Sincronizar",
                modifier = if (cargando) Modifier.rotate(giro) else Modifier
            )
        }
    }
}
