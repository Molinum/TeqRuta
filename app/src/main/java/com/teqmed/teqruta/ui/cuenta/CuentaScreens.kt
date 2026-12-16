package com.teqmed.teqruta.ui.cuenta

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.teqmed.teqruta.domain.validation.CampoCuenta
import com.teqmed.teqruta.ui.components.ErrorCard
import com.teqmed.teqruta.ui.components.TeqRutaTopBar
import com.teqmed.teqruta.ui.components.ValidatedTextField

@Composable
fun RegistroScreen(viewModel: RegistroViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    FormularioCuenta("Crear cuenta", onVolver) {
        AnimatedContent(targetState = estado.terminado, label = "registro") { terminado ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (terminado) {
                    MensajeExito(estado.mensaje)
                    Button(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Volver al inicio de sesión") }
                } else {
                    Text(
                        "Las cuentas nuevas son de técnico. El administrador te asigna tu jefe y activa la cuenta.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Campo(viewModel, estado, CampoCuenta.NOMBRE, "Nombre completo", Icons.Outlined.Person)
                    Campo(viewModel, estado, CampoCuenta.EMAIL, "Correo", Icons.Outlined.Email, KeyboardType.Email)
                    Campo(viewModel, estado, CampoCuenta.PASSWORD, "Contraseña", Icons.Outlined.Lock, esPassword = true)
                    Campo(viewModel, estado, CampoCuenta.CONFIRMAR, "Repite la contraseña", Icons.Outlined.Lock,
                        esPassword = true, ultimo = true)
                    ErrorCard(estado.errorGeneral)
                    BotonEnviar("Crear cuenta", estado.cargando, viewModel::onEnviar)
                }
            }
        }
    }
}

@Composable
fun RecuperarScreen(viewModel: RecuperarViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    FormularioCuenta("Recuperar contraseña", onVolver) {
        AnimatedContent(targetState = estado.paso to estado.terminado, label = "recuperar") { (paso, terminado) ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    terminado -> {
                        MensajeExito(estado.mensaje)
                        Button(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Ir a iniciar sesión") }
                    }
                    paso == 1 -> {
                        Text(
                            "Escribe el correo de tu cuenta y te enviaremos un código de 6 dígitos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Campo(viewModel, estado, CampoCuenta.EMAIL, "Correo", Icons.Outlined.Email, KeyboardType.Email,
                            ultimo = true)
                        ErrorCard(estado.errorGeneral)
                        BotonEnviar("Enviar código", estado.cargando, viewModel::onEnviar)
                    }
                    else -> {
                        MensajeExito(estado.mensaje)
                        Campo(viewModel, estado, CampoCuenta.CODIGO, "Código", Icons.Outlined.Key, KeyboardType.NumberPassword)
                        Campo(viewModel, estado, CampoCuenta.PASSWORD, "Contraseña nueva", Icons.Outlined.Lock, esPassword = true)
                        Campo(viewModel, estado, CampoCuenta.CONFIRMAR, "Repite la contraseña", Icons.Outlined.Lock,
                            esPassword = true, ultimo = true)
                        ErrorCard(estado.errorGeneral)
                        BotonEnviar("Cambiar contraseña", estado.cargando, viewModel::onEnviar)
                        TextButton(onClick = viewModel::onPedirOtroCodigo, modifier = Modifier.fillMaxWidth()) {
                            Text("Pedir otro código")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PerfilScreen(viewModel: PerfilViewModel, rol: String, permisos: List<String>, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    FormularioCuenta("Mi perfil", onVolver) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Outlined.Badge, contentDescription = null)
                Column {
                    Text("Perfil", style = MaterialTheme.typography.labelMedium)
                    Text(rol, style = MaterialTheme.typography.titleMedium)
                    permisos.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Campo(viewModel, estado, CampoCuenta.NOMBRE, "Nombre", Icons.Outlined.Person)
        Campo(viewModel, estado, CampoCuenta.EMAIL, "Correo", Icons.Outlined.Email, KeyboardType.Email)
        Text("Cambiar contraseña (opcional)", style = MaterialTheme.typography.titleSmall)
        Campo(viewModel, estado, CampoCuenta.PASSWORD, "Contraseña nueva", Icons.Outlined.LockReset, esPassword = true)
        Campo(viewModel, estado, CampoCuenta.CONFIRMAR, "Repite la contraseña nueva", Icons.Outlined.LockReset,
            esPassword = true)
        Text("Para guardar cualquier cambio confirma con tu contraseña actual.", style = MaterialTheme.typography.bodySmall)
        Campo(viewModel, estado, CampoCuenta.PASSWORD_ACTUAL, "Contraseña actual", Icons.Outlined.Lock,
            esPassword = true, ultimo = true)
        ErrorCard(estado.errorGeneral)
        AnimatedVisibility(visible = estado.mensaje != null) { MensajeExito(estado.mensaje) }
        BotonEnviar("Guardar cambios", estado.cargando, viewModel::onEnviar)
        OutlinedButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
    }
}

@Composable
private fun FormularioCuenta(titulo: String, onVolver: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    Scaffold(topBar = { TeqRutaTopBar(titulo, onVolver = onVolver) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenido
        )
    }
}

@Composable
private fun Campo(
    viewModel: FormularioCuentaViewModel,
    estado: CuentaFormState,
    campo: CampoCuenta,
    etiqueta: String,
    icono: ImageVector,
    tipo: KeyboardType = KeyboardType.Text,
    esPassword: Boolean = false,
    ultimo: Boolean = false
) {
    ValidatedTextField(
        value = estado.valor(campo),
        onValueChange = { viewModel.onCambio(campo, it) },
        label = etiqueta,
        leadingIcon = icono,
        error = estado.errores[campo],
        keyboardType = if (esPassword) KeyboardType.Password else tipo,
        imeAction = if (ultimo) ImeAction.Done else ImeAction.Next,
        onImeAction = { if (ultimo) viewModel.onEnviar() },
        isPassword = esPassword,
        enabled = !estado.cargando
    )
}

@Composable
private fun BotonEnviar(texto: String, cargando: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !cargando, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        if (cargando) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) else Text(texto)
    }
}

@Composable
private fun MensajeExito(mensaje: String?) {
    if (mensaje == null) return
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null)
            Text(mensaje, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
