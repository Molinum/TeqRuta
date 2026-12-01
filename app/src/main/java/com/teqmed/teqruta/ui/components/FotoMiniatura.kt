package com.teqmed.teqruta.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/** Descarga una foto del servidor por su nombre; la provee MainActivity. */
val LocalCargadorFotos = staticCompositionLocalOf<suspend (String) -> Bitmap?> { { null } }

/** Foto del odómetro con su etiqueta, descargada del servidor. */
@Composable
fun FotoMiniatura(etiqueta: String, ruta: String?, modifier: Modifier = Modifier) {
    val cargar = LocalCargadorFotos.current
    var cargando by remember(ruta) { mutableStateOf(ruta != null) }
    val imagen by produceState<ImageBitmap?>(initialValue = null, ruta) {
        value = ruta?.let { cargar(it)?.asImageBitmap() }
        cargando = false
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium)
        val foto = imagen
        if (foto != null) {
            Image(
                bitmap = foto,
                contentDescription = etiqueta,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp))
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().height(110.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            ruta == null -> "Sin foto"
                            cargando -> "Cargando…"
                            else -> "Foto no disponible"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
