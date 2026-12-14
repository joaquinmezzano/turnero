package com.turnero.app.ui.screens.horarios

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turnero.app.R
import com.turnero.app.ui.components.localeActual
import com.turnero.app.domain.model.HORA_MAXIMA_HORARIO
import com.turnero.app.domain.model.HORA_MINIMA_HORARIO
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** Conecta [HorariosViewModel] con [HorariosScreen]. */
@Composable
fun HorariosRoute(
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HorariosViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HorariosScreen(
        uiState = uiState,
        onVolver = onVolver,
        onCambiarAbierto = viewModel::cambiarAbierto,
        onCambiarInicio = viewModel::cambiarInicio,
        onCambiarFin = viewModel::cambiarFin,
        onReintentar = viewModel::reintentar,
        modifier = modifier,
    )
}

/**
 * Pintor de los horarios de atención: 7 filas, de lunes a domingo, sin estado propio.
 *
 * Cada control guarda al confirmarse (no hay "Guardar" global) y el error de un día se
 * muestra en su fila. Los selectores solo ofrecen horas válidas (inicio 06:00–22:00, cierre
 * desde inicio + 1 h hasta 23:00); la validación autoritativa sigue en `domain`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HorariosScreen(
    uiState: HorariosUiState,
    onVolver: () -> Unit,
    onCambiarAbierto: (DayOfWeek, Boolean) -> Unit,
    onCambiarInicio: (DayOfWeek, LocalTime) -> Unit,
    onCambiarFin: (DayOfWeek, LocalTime) -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.horarios_titulo)) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.horarios_volver_desc),
                        )
                    }
                },
            )
        },
        // Los insets los consume el `Scaffold` de `TurneroNavGraph` (ver su KDoc).
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        when {
            uiState.cargando -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            uiState.errorCargaRes != null -> EstadoError(padding, uiState.errorCargaRes, onReintentar)

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.dias, key = { it.dia }) { dia ->
                    FilaHorario(
                        horario = dia,
                        errorRes = uiState.errores[dia.dia],
                        onCambiarAbierto = { onCambiarAbierto(dia.dia, it) },
                        onCambiarInicio = { onCambiarInicio(dia.dia, it) },
                        onCambiarFin = { onCambiarFin(dia.dia, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EstadoError(contentPadding: PaddingValues, errorRes: Int, onReintentar: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onReintentar) {
                Text(stringResource(R.string.reintentar))
            }
        }
    }
}

@Composable
private fun FilaHorario(
    horario: HorarioDiaUi,
    errorRes: Int?,
    onCambiarAbierto: (Boolean) -> Unit,
    onCambiarInicio: (LocalTime) -> Unit,
    onCambiarFin: (LocalTime) -> Unit,
) {
    val locale = localeActual()
    val nombreDia = horario.dia.getDisplayName(TextStyle.FULL, locale)
    val abiertoDesc = stringResource(R.string.horarios_abierto_desc, nombreDia)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = nombreDia.replaceFirstChar { it.titlecase(locale) },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(if (horario.abierto) R.string.horarios_abierto else R.string.horarios_cerrado),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Switch(
                    checked = horario.abierto,
                    onCheckedChange = onCambiarAbierto,
                    modifier = Modifier.semantics { contentDescription = abiertoDesc },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectorHora(
                    etiqueta = stringResource(R.string.horarios_inicio),
                    rotuloAccion = stringResource(R.string.horarios_inicio_desc, nombreDia, horario.horaInicio.format(FORMATO_HORA)),
                    hora = horario.horaInicio,
                    opciones = horasEntre(HORA_MINIMA_HORARIO, HORA_MAXIMA_HORARIO.minusHours(1)),
                    habilitado = horario.abierto,
                    onElegir = onCambiarInicio,
                    modifier = Modifier.weight(1f),
                )
                SelectorHora(
                    etiqueta = stringResource(R.string.horarios_fin),
                    rotuloAccion = stringResource(R.string.horarios_fin_desc, nombreDia, horario.horaFin.format(FORMATO_HORA)),
                    hora = horario.horaFin,
                    opciones = horasEntre(horario.horaInicio.plusHours(1), HORA_MAXIMA_HORARIO),
                    habilitado = horario.abierto,
                    onElegir = onCambiarFin,
                    modifier = Modifier.weight(1f),
                )
            }
            if (errorRes != null) {
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/**
 * Botón con la hora elegida que abre un menú de horas en punto. Deshabilitado con el día
 * cerrado: las horas se conservan, pero no rigen.
 */
@Composable
private fun SelectorHora(
    etiqueta: String,
    rotuloAccion: String,
    hora: LocalTime,
    opciones: List<LocalTime>,
    habilitado: Boolean,
    onElegir: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    var abierto by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { abierto = true },
            enabled = habilitado,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = rotuloAccion },
        ) {
            Text(text = stringResource(R.string.horarios_selector, etiqueta, hora.format(FORMATO_HORA)))
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(opcion.format(FORMATO_HORA)) },
                    onClick = {
                        abierto = false
                        if (opcion != hora) onElegir(opcion)
                    },
                )
            }
        }
    }
}

/** Horas en punto de [desde] a [hasta], ambas inclusive. */
private fun horasEntre(desde: LocalTime, hasta: LocalTime): List<LocalTime> =
    (desde.hour..hasta.hour).map { LocalTime.of(it, 0) }

private val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
