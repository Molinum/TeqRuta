package com.teqmed.teqruta.ui.admin

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.teqmed.teqruta.domain.combustible.PrecioOficial
import com.teqmed.teqruta.ui.components.FormDialog
import com.teqmed.teqruta.ui.components.ValidatedTextField
import com.teqmed.teqruta.ui.util.formatearFecha
import com.teqmed.teqruta.ui.util.formatearPesos

@Composable
fun TarifaScreen(viewModel: TarifaViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val ahora = System.currentTimeMillis()

    MantenedorScaffold("Tarifa de combustible", onVolver, viewModel::nuevo, mensaje = null) {
        item {
            PrecioOficialCard(
                estado = estado.oficial,
                onUsar = viewModel::usarPrecioOficial,
                onReintentar = { viewModel.consultarPrecioOficial(forzar = true) }
            )
        }
        items(estado.tarifas, key = { it.id }) { t ->
            val situacion = when {
                t.id == estado.vigenteId -> "Vigente"
                t.vigenteDesde > ahora -> "Programada"
                else -> "Anterior"
            }
            ItemMantenedor(
                titulo = "${formatearPesos(t.precioLitro)} por litro",
                detalle = "$situacion · desde ${formatearFecha(t.vigenteDesde)}",
                onEditar = null,
                modifier = Modifier.animateItem()
            )
        }
    }

    estado.form?.let { f ->
        FormDialog(
            titulo = "Nueva tarifa",
            onGuardar = viewModel::guardar,
            onCancelar = viewModel::cerrarForm,
            guardando = f.guardando,
            errorGeneral = f.errorGeneral
        ) {
            ValidatedTextField(f.precio, viewModel::onPrecioChange, "Precio por litro (CLP)", Icons.Outlined.LocalGasStation,
                error = f.errores[CampoTarifa.PRECIO], keyboardType = KeyboardType.Decimal, enabled = !f.guardando)
            ValidatedTextField(f.vigenteDesde, viewModel::onVigenciaChange, "Vigente desde", Icons.Outlined.CalendarMonth,
                error = f.errores[CampoTarifa.VIGENCIA], helper = "dd-MM-aaaa",
                imeAction = ImeAction.Done, onImeAction = viewModel::guardar, enabled = !f.guardando)
        }
    }
}

/**
 * Precio oficial de la región del Biobío según la API de la CNE. Es solo una referencia: si la
 * consulta falla, el resto de la pantalla sigue funcionando y se puede registrar la tarifa a mano.
 */
@Composable
private fun PrecioOficialCard(
    estado: PrecioOficialState,
    onUsar: (PrecioOficial) -> Unit,
    onReintentar: () -> Unit
) {
    ElevatedCard(Modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Precio oficial (CNE · Biobío)", style = MaterialTheme.typography.titleSmall)
            when (estado) {
                PrecioOficialState.Cargando -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Consultando la CNE...", style = MaterialTheme.typography.bodyMedium)
                }
                is PrecioOficialState.Disponible -> {
                    estado.precios.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${p.tipo.etiqueta}: ${formatearPesos(p.precioLitro)} por litro")
                                Text(
                                    "Mediana de ${p.estaciones} estaciones",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onUsar(p) }) { Text("Usar") }
                        }
                    }
                }
                is PrecioOficialState.NoDisponible -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(estado.mensaje, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onReintentar) { Text("Reintentar") }
                }
            }
        }
    }
}
