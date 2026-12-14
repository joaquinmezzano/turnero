package com.turnero.app.ui.screens.turnos

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.rememberDatePickerState
import com.turnero.app.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Alta / edición de un bloqueo, sin salir de la agenda.
 *
 * Qué diálogo está abierto, su error y si hay una escritura en curso viven en el ViewModel
 * (`DialogoBloqueo`). Acá solo viven los campos del formulario, con `rememberSaveable` para
 * que una rotación no borre lo cargado. La clave es el id del bloqueo y no el objeto entero,
 * porque el `Flow` reemite con `updatedAt` nuevo y el formulario se resetearía solo.
 *
 * **El diálogo no se cierra si la escritura falla.** El ViewModel lo deja abierto con el
 * `errorRes` inline. Cerrar y perder lo cargado por un solapamiento sería el peor final
 * posible para el flujo.
 *
 * Con [guardando] en `true` los botones se deshabilitan y el diálogo no se descarta: es la
 * guarda visual contra el doble toque (la autoritativa está en el ViewModel).
 *
 * La validación de rango es espejo de la del use case para dar feedback inmediato; la
 * autoritativa sigue siendo `domain`. Los horarios son los de la ventana fija: inicio
 * 08:00–22:00 y fin 09:00–23:00, con el fin exclusivo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BloqueoEditorDialog(
    bloqueo: BloqueoConFila?,
    fechaInicial: LocalDate,
    horaInicial: LocalTime,
    @StringRes errorRes: Int?,
    guardando: Boolean,
    onGuardar: (LocalDate, LocalTime, LocalDate, LocalTime, String?) -> Unit,
    onEliminar: () -> Unit,
    onDescartar: () -> Unit,
) {
    val clave = bloqueo?.bloqueo?.id
    var inicioFecha by rememberSaveable(clave) {
        mutableStateOf(bloqueo?.fechaInicio ?: fechaInicial)
    }
    var inicioHora by rememberSaveable(clave) {
        mutableStateOf(bloqueo?.horaInicio ?: horaInicial)
    }
    var finFecha by rememberSaveable(clave) {
        mutableStateOf(bloqueo?.fechaFin ?: fechaInicial)
    }
    var finHora by rememberSaveable(clave) {
        mutableStateOf(bloqueo?.horaFin ?: horaInicial.plusHours(1))
    }
    var motivo by rememberSaveable(clave) { mutableStateOf(bloqueo?.bloqueo?.motivo.orEmpty()) }
    var intentarGuardar by rememberSaveable(clave) { mutableStateOf(false) }
    var confirmarBorrado by rememberSaveable(clave) { mutableStateOf(false) }

    val rangoValido = finFecha.atTime(finHora).isAfter(inicioFecha.atTime(inicioHora))

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text(stringResource(R.string.bloqueo_borrar_titulo)) },
            text = { Text(stringResource(R.string.bloqueo_borrar_cuerpo)) },
            confirmButton = {
                TextButton(
                    enabled = !guardando,
                    onClick = {
                        // El error de la baja, si llega, se muestra en el editor: cerrar la
                        // confirmación antes deja ver el mensaje inline.
                        confirmarBorrado = false
                        onEliminar()
                    },
                ) {
                    Text(stringResource(R.string.accion_eliminar))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmarBorrado = false }) {
                    Text(stringResource(R.string.accion_cancelar))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!guardando) onDescartar() },
        title = {
            Text(
                stringResource(
                    if (bloqueo == null) R.string.bloqueo_dialogo_nuevo
                    else R.string.bloqueo_dialogo_editar,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.bloqueo_inicio),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectorFecha(
                        valor = inicioFecha,
                        rotuloAccion = stringResource(R.string.bloqueo_fecha_inicio_desc),
                        onCambio = { inicioFecha = it },
                        modifier = Modifier.weight(1.2f),
                    )
                    SelectorHora(
                        valor = inicioHora,
                        etiqueta = stringResource(R.string.bloqueo_hora),
                        horas = HORAS_INICIO,
                        onCambio = { inicioHora = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = stringResource(R.string.bloqueo_fin),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectorFecha(
                        valor = finFecha,
                        rotuloAccion = stringResource(R.string.bloqueo_fecha_fin_desc),
                        onCambio = { finFecha = it },
                        modifier = Modifier.weight(1.2f),
                    )
                    SelectorHora(
                        valor = finHora,
                        etiqueta = stringResource(R.string.bloqueo_hora),
                        horas = HORAS_FIN,
                        onCambio = { finHora = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                TextButton(
                    onClick = {
                        // "Todo el día" cubre la ventana completa: 08:00 → 23:00. Sin el
                        // cierre en 23:00, la última hora (22:00) quedaría agendable.
                        inicioHora = HORA_APERTURA
                        finHora = HORA_CIERRE
                        if (bloqueo == null) {
                            inicioFecha = fechaInicial
                            finFecha = fechaInicial
                        }
                    },
                ) {
                    Text(stringResource(R.string.bloqueo_todo_el_dia))
                }

                OutlinedTextField(
                    value = motivo,
                    onValueChange = { motivo = it },
                    label = { Text(stringResource(R.string.bloqueo_motivo)) },
                    supportingText = { Text(stringResource(R.string.bloqueo_motivo_ayuda)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (intentarGuardar && !rangoValido) {
                    Text(
                        text = stringResource(R.string.error_bloqueo_fin_antes_de_inicio),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (errorRes != null) {
                    Text(
                        text = stringResource(errorRes),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !guardando,
                onClick = {
                    intentarGuardar = true
                    if (rangoValido) {
                        onGuardar(
                            inicioFecha,
                            inicioHora,
                            finFecha,
                            finHora,
                            motivo.ifBlank { null },
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.accion_guardar))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (bloqueo != null) {
                    TextButton(enabled = !guardando, onClick = { confirmarBorrado = true }) {
                        Text(stringResource(R.string.accion_eliminar))
                    }
                }
                TextButton(enabled = !guardando, onClick = onDescartar) {
                    Text(stringResource(R.string.accion_cancelar))
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorFecha(
    valor: LocalDate,
    rotuloAccion: String,
    onCambio: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mostrarSelector by remember { mutableStateOf(false) }
    // No es un `OutlinedButton`: el botón no expone `onClickLabel`, y sin él TalkBack lee
    // solo la fecha, sin decir si es la de inicio o la de fin. Con el rótulo de acción se
    // anuncia "dd/MM/yyyy, doble toque para elegir la fecha de inicio", sin doble lectura.
    val forma = MaterialTheme.shapes.small
    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(forma)
            .border(1.dp, MaterialTheme.colorScheme.outline, forma)
            .clickable(onClickLabel = rotuloAccion, role = Role.Button) { mostrarSelector = true }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = valor.format(FORMATO_FECHA),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (mostrarSelector) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = valor.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { mostrarSelector = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        estado.selectedDateMillis?.let { onCambio(it.aLocalDateUtc()) }
                        mostrarSelector = false
                    },
                ) {
                    Text(stringResource(R.string.accion_aceptar))
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarSelector = false }) {
                    Text(stringResource(R.string.accion_cancelar))
                }
            },
        ) {
            DatePicker(state = estado)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorHora(
    valor: LocalTime,
    etiqueta: String,
    horas: List<LocalTime>,
    onCambio: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expandido by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expandido,
        onExpandedChange = { expandido = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = valor.format(FORMATO_HORA),
            onValueChange = {},
            readOnly = true,
            label = { Text(etiqueta) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandido) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false },
        ) {
            horas.forEach { hora ->
                DropdownMenuItem(
                    text = { Text(hora.format(FORMATO_HORA)) },
                    onClick = {
                        onCambio(hora)
                        expandido = false
                    },
                )
            }
        }
    }
}

/**
 * La fecha del `DatePicker` viaja como milisegundos UTC del inicio del día. Convertirla con
 * la zona del dispositivo correría un día para atrás o adelante según el offset, así que se
 * usa UTC en los dos sentidos.
 */
private fun Long.aLocalDateUtc(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private val HORA_APERTURA: LocalTime = LocalTime.of(8, 0)
private val HORA_CIERRE: LocalTime = LocalTime.of(23, 0)
private val HORAS_INICIO: List<LocalTime> =
    (0 until 15).map { HORA_APERTURA.plusHours(it.toLong()) }
private val HORAS_FIN: List<LocalTime> =
    (1..15).map { HORA_APERTURA.plusHours(it.toLong()) }
private val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
