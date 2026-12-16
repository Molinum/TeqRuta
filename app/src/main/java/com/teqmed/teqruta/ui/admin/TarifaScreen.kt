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
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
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
import com.teqmed.teqruta.domain.combustible.TipoCombustible
import com.teqmed.teqruta.ui.components.DropdownField
import com.teqmed.teqruta.ui.components.LocalOpciones
import com.teqmed.teqruta.ui.components.FormDialog
import com.teqmed.teqruta.ui.components.ValidatedTextField
import com.teqmed.teqruta.ui.util.formatearFecha
import com.teqmed.teqruta.ui.util.formatearPesos
import kotlin.math.roundToInt

@Composable
fun TarifaScreen(viewModel: TarifaViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val ahora = System.currentTimeMillis()

    MantenedorScaffold("Tarifas de combustible", onVolver, viewModel::nuevo, mensaje = null) {
        item {
            CombustiblesCard(
                combustibles = estado.combustibles,
                oficial = estado.oficial,
                onActualizar = viewModel::usarPrecioOficial,
                onReintentar = { viewModel.consultarPrecioOficial(forzar = true) }
            )
        }
        item {
            Text("Historial", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        }
        items(estado.tarifas, key = { it.id }) { t ->
            val situacion = when {
                t.id in estado.vigenteIds -> "Vigente"
                t.vigenteDesde > ahora -> "Programada"
                else -> "Anterior"
            }
            ItemMantenedor(
                titulo = "${t.combustible.etiqueta} · ${formatearPesos(t.precioLitro)} por litro",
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
            DropdownField(
                label = "Combustible", options = LocalOpciones.current.de<TipoCombustible>(), selected = f.combustible,
                onSelected = viewModel::onCombustibleChange, optionLabel = LocalOpciones.current::etiqueta,
                leadingIcon = Icons.Outlined.LocalGasStation, error = f.errores[CampoTarifa.COMBUSTIBLE],
                enabled = !f.guardando
            )
            ValidatedTextField(f.precio, viewModel::onPrecioChange, "Precio por litro (CLP)", Icons.Outlined.Payments,
                error = f.errores[CampoTarifa.PRECIO], keyboardType = KeyboardType.Decimal, enabled = !f.guardando)
            ValidatedTextField(f.vigenteDesde, viewModel::onVigenciaChange, "Vigente desde", Icons.Outlined.CalendarMonth,
                error = f.errores[CampoTarifa.VIGENCIA], helper = "dd-MM-aaaa",
                imeAction = ImeAction.Done, onImeAction = viewModel::guardar, enabled = !f.guardando)
        }
    }
}

/**
 * Cada combustible con su tarifa vigente y el precio de referencia de la CNE (mediana de las
 * estaciones del Biobío). Si la CNE no responde se sigue mostrando la tarifa y se puede registrar
 * una nueva a mano con el botón +.
 */
@Composable
private fun CombustiblesCard(
    combustibles: List<ResumenCombustible>,
    oficial: PrecioOficialState,
    onActualizar: (PrecioOficial) -> Unit,
    onReintentar: () -> Unit
) {
    ElevatedCard(Modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tarifas vigentes y precio de referencia", style = MaterialTheme.typography.titleSmall)
            when (oficial) {
                PrecioOficialState.Cargando -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Consultando la CNE...", style = MaterialTheme.typography.bodyMedium)
                }
                is PrecioOficialState.Disponible -> Text(
                    "Referencia: mediana de los precios informados a la CNE por las estaciones del Biobío.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                is PrecioOficialState.NoDisponible -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(oficial.mensaje, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onReintentar) { Text("Reintentar") }
                }
            }
            combustibles.forEach { c ->
                HorizontalDivider()
                FilaCombustible(c, onActualizar)
            }
        }
    }
}

@Composable
private fun FilaCombustible(c: ResumenCombustible, onActualizar: (PrecioOficial) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.tipo.etiqueta, style = MaterialTheme.typography.titleSmall)
            Text(
                c.vigente?.let { "Tarifa: ${formatearPesos(it.precioLitro)} por litro" } ?: "Sin tarifa vigente",
                style = MaterialTheme.typography.bodyMedium,
                color = if (c.vigente == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            c.referencia?.let { r ->
                val diferencia = c.diferencia?.let { d ->
                    val pct = (d * 100).roundToInt()
                    when {
                        pct > 0 -> " · tarifa $pct% sobre la referencia"
                        pct < 0 -> " · tarifa ${-pct}% bajo la referencia"
                        else -> " · igual a la referencia"
                    }
                }.orEmpty()
                Text(
                    "CNE: ${formatearPesos(r.precioLitro)} (${r.estaciones} estaciones)$diferencia",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                when (c.vehiculos) {
                    0 -> "Ningún vehículo activo lo usa"
                    1 -> "Lo usa 1 vehículo activo"
                    else -> "Lo usan ${c.vehiculos} vehículos activos"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        c.referencia?.let { r -> TextButton(onClick = { onActualizar(r) }) { Text("Actualizar") } }
    }
}
