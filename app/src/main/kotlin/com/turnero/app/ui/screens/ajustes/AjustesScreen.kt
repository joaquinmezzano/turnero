package com.turnero.app.ui.screens.ajustes

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turnero.app.R
import com.turnero.app.core.notification.gestionaAlarmasExactas
import com.turnero.app.core.notification.intentAjustesNotificaciones
import com.turnero.app.core.notification.intentPermisoAlarmasExactas
import com.turnero.app.core.notification.notificacionesPermitidas
import com.turnero.app.core.notification.puedeProgramarAlarmasExactas
import com.turnero.app.core.notification.requierePermisoNotificaciones
import com.turnero.app.domain.recordatorio.Anticipacion

/**
 * Conecta [AjustesViewModel] con [AjustesScreen] y resuelve lo que es de Android: el estado
 * de los permisos (releído en cada `ON_RESUME`, para reflejar lo que el usuario cambió en la
 * configuración del sistema) y los intents a esas pantallas.
 */
@Composable
fun AjustesRoute(
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AjustesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val refrescarPermisos = {
        viewModel.actualizarPermisos(
            notificaciones = context.notificacionesPermitidas(),
            alarmasExactas = context.puedeProgramarAlarmasExactas(),
        )
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refrescarPermisos() }

    // Si el sistema ya no muestra el diálogo (denegado dos veces) o el permiso está pero
    // las notificaciones están apagadas, el único camino es la configuración del sistema.
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!context.notificacionesPermitidas()) context.startActivity(context.intentAjustesNotificaciones())
        refrescarPermisos()
    }

    AjustesScreen(
        uiState = uiState,
        mostrarAlarmasExactas = gestionaAlarmasExactas(),
        onVolver = onVolver,
        onCambiarAnticipacion = viewModel::cambiarAnticipacion,
        accionesMensajes = AccionesMensajes(
            onEditarPlantilla = viewModel::editarPlantilla,
            onGuardarPlantilla = viewModel::guardarPlantilla,
            onRestaurarPlantilla = viewModel::restaurarPlantilla,
            onEditarPrefijo = viewModel::editarPrefijo,
            onGuardarPrefijo = viewModel::guardarPrefijo,
        ),
        onActivarNotificaciones = {
            if (requierePermisoNotificaciones()) {
                pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(context.intentAjustesNotificaciones())
            }
        },
        onActivarAlarmasExactas = {
            if (gestionaAlarmasExactas()) context.startActivity(context.intentPermisoAlarmasExactas())
        },
        modifier = modifier,
    )
}

/** Callbacks de la sección de mensajes, agrupados para no inflar la firma de [AjustesScreen]. */
data class AccionesMensajes(
    val onEditarPlantilla: (String) -> Unit = {},
    val onGuardarPlantilla: () -> Unit = {},
    val onRestaurarPlantilla: () -> Unit = {},
    val onEditarPrefijo: (String) -> Unit = {},
    val onGuardarPrefijo: () -> Unit = {},
)

/** Pintor de Ajustes: Recordatorios y Mensajes al cliente. Sin estado propio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesScreen(
    uiState: AjustesUiState,
    mostrarAlarmasExactas: Boolean,
    onVolver: () -> Unit,
    onCambiarAnticipacion: (Anticipacion) -> Unit,
    onActivarNotificaciones: () -> Unit,
    onActivarAlarmasExactas: () -> Unit,
    modifier: Modifier = Modifier,
    accionesMensajes: AccionesMensajes = AccionesMensajes(),
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ajustes_titulo)) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.ajustes_volver_desc),
                        )
                    }
                },
            )
        },
        // Los insets los consume el `Scaffold` de `TurneroNavGraph` (ver su KDoc).
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        if (uiState.cargando) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.ajustes_seccion_recordatorios),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            uiState.errorRes?.let {
                Text(
                    text = stringResource(it),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            SelectorAnticipacion(uiState, onCambiarAnticipacion)
            HorizontalDivider()
            EstadoPermiso(
                titulo = stringResource(R.string.ajustes_notificaciones_titulo),
                permitido = uiState.notificacionesPermitidas,
                textoPermitido = stringResource(R.string.ajustes_notificaciones_activas),
                textoDenegado = stringResource(R.string.ajustes_notificaciones_inactivas),
                accion = stringResource(R.string.ajustes_notificaciones_activar),
                onAccion = onActivarNotificaciones,
            )
            if (mostrarAlarmasExactas) {
                HorizontalDivider()
                EstadoPermiso(
                    titulo = stringResource(R.string.ajustes_alarmas_titulo),
                    permitido = uiState.alarmasExactasPermitidas,
                    textoPermitido = stringResource(R.string.ajustes_alarmas_activas),
                    textoDenegado = stringResource(R.string.ajustes_alarmas_inactivas),
                    accion = stringResource(R.string.ajustes_alarmas_activar),
                    onAccion = onActivarAlarmasExactas,
                )
            }
            HorizontalDivider()
            SeccionMensajes(uiState, accionesMensajes)
        }
    }
}

@Composable
private fun SeccionMensajes(uiState: AjustesUiState, acciones: AccionesMensajes) {
    val plantillaPorDefecto = stringResource(R.string.contacto_plantilla_por_defecto)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.ajustes_seccion_mensajes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        uiState.errorContactoRes?.let {
            Text(
                text = stringResource(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedTextField(
            value = uiState.borradorPlantilla ?: uiState.plantillaGuardada ?: plantillaPorDefecto,
            onValueChange = acciones.onEditarPlantilla,
            label = { Text(stringResource(R.string.ajustes_plantilla_titulo)) },
            supportingText = { Text(stringResource(R.string.ajustes_plantilla_ayuda)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = acciones.onGuardarPlantilla, enabled = uiState.plantillaModificada) {
                Text(stringResource(R.string.ajustes_guardar))
            }
            TextButton(
                onClick = acciones.onRestaurarPlantilla,
                enabled = uiState.usaPlantillaPropia || uiState.plantillaModificada,
            ) {
                Text(stringResource(R.string.ajustes_plantilla_restaurar))
            }
        }
        OutlinedTextField(
            value = uiState.borradorPrefijo ?: uiState.prefijoPais,
            onValueChange = acciones.onEditarPrefijo,
            label = { Text(stringResource(R.string.ajustes_prefijo_titulo)) },
            supportingText = { Text(stringResource(R.string.ajustes_prefijo_ayuda)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = acciones.onGuardarPrefijo, enabled = uiState.prefijoModificado) {
            Text(stringResource(R.string.ajustes_guardar))
        }
    }
}

@Composable
private fun SelectorAnticipacion(uiState: AjustesUiState, onCambiar: (Anticipacion) -> Unit) {
    Column(modifier = Modifier.selectableGroup()) {
        Text(
            text = stringResource(R.string.ajustes_anticipacion_titulo),
            style = MaterialTheme.typography.bodyLarge,
        )
        uiState.opciones.forEach { opcion ->
            val seleccionada = opcion == uiState.anticipacion
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = seleccionada, role = Role.RadioButton, onClick = { onCambiar(opcion) })
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // El `Row` es el control: el `RadioButton` no tiene click propio para que
                // TalkBack lea la fila entera como un solo elemento.
                RadioButton(selected = seleccionada, onClick = null)
                Text(
                    text = stringResource(opcion.etiqueta()),
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun EstadoPermiso(
    titulo: String,
    permitido: Boolean,
    textoPermitido: String,
    textoDenegado: String,
    accion: String,
    onAccion: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = titulo, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = if (permitido) textoPermitido else textoDenegado,
            style = MaterialTheme.typography.bodyMedium,
            color = if (permitido) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
        if (!permitido) {
            OutlinedButton(onClick = onAccion) { Text(accion) }
        }
    }
}

private fun Anticipacion.etiqueta(): Int = when (this) {
    Anticipacion.SIN_RECORDATORIO -> R.string.anticipacion_sin_recordatorio
    Anticipacion.MINUTOS_15 -> R.string.anticipacion_15_min
    Anticipacion.MINUTOS_30 -> R.string.anticipacion_30_min
    Anticipacion.HORA_1 -> R.string.anticipacion_1_hora
    Anticipacion.HORAS_2 -> R.string.anticipacion_2_horas
}
