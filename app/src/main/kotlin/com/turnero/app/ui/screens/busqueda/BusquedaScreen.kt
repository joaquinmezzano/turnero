package com.turnero.app.ui.screens.busqueda

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turnero.app.R
import com.turnero.app.domain.busqueda.PeriodoBusqueda
import com.turnero.app.domain.busqueda.TurnoEncontrado
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.domain.model.Servicio
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID

@Composable
fun BusquedaRoute(
    onAbrirTurno: (UUID) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BusquedaViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BusquedaScreen(
        uiState = uiState,
        acciones = AccionesBusqueda(
            onCambiarTexto = viewModel::cambiarTexto,
            onCambiarPeriodo = viewModel::cambiarPeriodo,
            onCambiarServicio = viewModel::cambiarServicio,
            onAlternarEstado = viewModel::alternarEstado,
            onLimpiar = viewModel::limpiarFiltros,
            onAbrirTurno = onAbrirTurno,
        ),
        modifier = modifier,
    )
}

/** Callbacks de la pantalla, agrupados para que la firma de [BusquedaScreen] no crezca. */
data class AccionesBusqueda(
    val onCambiarTexto: (String) -> Unit = {},
    val onCambiarPeriodo: (PeriodoBusqueda) -> Unit = {},
    val onCambiarServicio: (UUID?) -> Unit = {},
    val onAlternarEstado: (EstadoTurno) -> Unit = {},
    val onLimpiar: () -> Unit = {},
    val onAbrirTurno: (UUID) -> Unit = {},
)

/**
 * Búsqueda de turnos por cliente, período, servicio y estado. Pinta el estado; lo único que
 * recuerda por su cuenta es si los menús y el selector de fechas están abiertos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusquedaScreen(
    uiState: BusquedaUiState,
    acciones: AccionesBusqueda,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.busqueda_titulo)) }) },
        // Los insets los consume el `Scaffold` de `TurneroNavGraph` (ver su KDoc).
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Filtros(uiState, acciones)
            HorizontalDivider()
            Resultados(uiState, acciones.onAbrirTurno)
        }
    }
}

@Composable
private fun Filtros(uiState: BusquedaUiState, acciones: AccionesBusqueda) {
    val filtro = uiState.filtro
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedTextField(
            value = filtro.texto,
            onValueChange = acciones.onCambiarTexto,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.busqueda_texto_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (filtro.texto.isNotEmpty()) {
                    IconButton(onClick = { acciones.onCambiarTexto("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.busqueda_borrar_texto))
                    }
                }
            },
        )
        FilaPeriodo(filtro.periodo, acciones.onCambiarPeriodo)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectorServicio(uiState, acciones.onCambiarServicio)
            EstadoTurno.entries.forEach { estado ->
                FilterChip(
                    selected = estado in filtro.estados,
                    onClick = { acciones.onAlternarEstado(estado) },
                    label = { Text(stringResource(estado.nombre())) },
                )
            }
        }
        if (uiState.filtrosActivos) {
            TextButton(onClick = acciones.onLimpiar) { Text(stringResource(R.string.busqueda_limpiar)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilaPeriodo(periodo: PeriodoBusqueda, onCambiar: (PeriodoBusqueda) -> Unit) {
    var elegirRango by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            PeriodoBusqueda.Proximos to R.string.busqueda_periodo_proximos,
            PeriodoBusqueda.Pasados to R.string.busqueda_periodo_pasados,
            PeriodoBusqueda.Todos to R.string.busqueda_periodo_todos,
        ).forEach { (opcion, etiqueta) ->
            FilterChip(
                selected = periodo == opcion,
                onClick = { onCambiar(opcion) },
                label = { Text(stringResource(etiqueta)) },
            )
        }
        FilterChip(
            selected = periodo is PeriodoBusqueda.Rango,
            onClick = { elegirRango = true },
            label = {
                Text(
                    if (periodo is PeriodoBusqueda.Rango) {
                        stringResource(
                            R.string.busqueda_periodo_rango_elegido,
                            periodo.desde.format(FORMATO_FECHA_CORTA),
                            periodo.hasta.format(FORMATO_FECHA_CORTA),
                        )
                    } else {
                        stringResource(R.string.busqueda_periodo_rango)
                    },
                )
            },
        )
    }
    if (elegirRango) {
        DialogoRango(
            inicial = periodo as? PeriodoBusqueda.Rango,
            onElegir = {
                onCambiar(it)
                elegirRango = false
            },
            onDescartar = { elegirRango = false },
        )
    }
}

/**
 * El `DateRangePicker` trabaja en milisegundos **UTC** de medianoche: se convierte con
 * `ZoneOffset.UTC` y no con la zona del teléfono, o el día elegido se corre uno en zonas
 * negativas como la de Argentina.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoRango(
    inicial: PeriodoBusqueda.Rango?,
    onElegir: (PeriodoBusqueda.Rango) -> Unit,
    onDescartar: () -> Unit,
) {
    val estado = rememberDateRangePickerState(
        initialSelectedStartDateMillis = inicial?.desde?.aMillisUtc(),
        initialSelectedEndDateMillis = inicial?.hasta?.aMillisUtc(),
    )
    DatePickerDialog(
        onDismissRequest = onDescartar,
        confirmButton = {
            TextButton(
                enabled = estado.selectedStartDateMillis != null,
                onClick = {
                    val desde = estado.selectedStartDateMillis?.aLocalDateUtc() ?: return@TextButton
                    // Sin fin elegido, el rango es ese único día.
                    val hasta = estado.selectedEndDateMillis?.aLocalDateUtc() ?: desde
                    onElegir(PeriodoBusqueda.Rango(desde, hasta))
                },
            ) { Text(stringResource(R.string.accion_aceptar)) }
        },
        dismissButton = {
            TextButton(onClick = onDescartar) { Text(stringResource(R.string.accion_cancelar)) }
        },
    ) {
        DateRangePicker(state = estado, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SelectorServicio(uiState: BusquedaUiState, onCambiar: (UUID?) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = uiState.filtro.servicioId != null,
            onClick = { abierto = true },
            label = {
                Text(
                    text = uiState.nombreServicioElegido ?: stringResource(R.string.busqueda_servicio_todos),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.busqueda_servicio_todos)) },
                onClick = {
                    onCambiar(null)
                    abierto = false
                },
            )
            uiState.servicios.forEach { servicio: Servicio ->
                DropdownMenuItem(
                    text = { Text(servicio.nombre) },
                    onClick = {
                        onCambiar(servicio.id)
                        abierto = false
                    },
                )
            }
        }
    }
}

@Composable
private fun Resultados(uiState: BusquedaUiState, onAbrirTurno: (UUID) -> Unit) {
    when {
        uiState.cargando -> Centrado { CircularProgressIndicator() }

        uiState.errorRes != null -> Centrado {
            Text(
                text = stringResource(uiState.errorRes),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        uiState.resultados.isEmpty() -> Centrado {
            Text(
                text = stringResource(R.string.busqueda_sin_resultados),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "cantidad") {
                Text(
                    text = pluralStringResource(
                        R.plurals.turnos_resumen_cantidad,
                        uiState.resultados.size,
                        uiState.resultados.size,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(uiState.resultados, key = { it.turno.id }) { encontrado ->
                FilaResultado(encontrado, onClick = { onAbrirTurno(encontrado.turno.id) })
            }
        }
    }
}

@Composable
private fun FilaResultado(encontrado: TurnoEncontrado, onClick: () -> Unit) {
    val local = encontrado.turno.inicio.atZone(ZoneId.systemDefault())
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            // El color del servicio es un dato del usuario, no del tema: viene de su paleta.
            val color = encontrado.servicioColor?.let(::Color) ?: MaterialTheme.colorScheme.outline
            Box(
                Modifier
                    .size(12.dp)
                    .background(color, CircleShape),
            )
        },
        headlineContent = { Text(encontrado.clienteNombre, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                text = stringResource(
                    R.string.busqueda_resultado_detalle,
                    encontrado.servicioNombre,
                    local.toLocalDate().format(FORMATO_FECHA),
                    local.toLocalTime().format(FORMATO_HORA),
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Text(
                text = stringResource(encontrado.turno.estado.nombre()),
                style = MaterialTheme.typography.labelMedium,
            )
        },
    )
}

@Composable
private fun Centrado(contenido: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) { contenido() }
}

@StringRes
private fun EstadoTurno.nombre(): Int = when (this) {
    EstadoTurno.PENDIENTE -> R.string.estado_turno_pendiente
    EstadoTurno.CONFIRMADO -> R.string.estado_turno_confirmado
    EstadoTurno.ATENDIDO -> R.string.estado_turno_atendido
    EstadoTurno.AUSENTE -> R.string.estado_turno_ausente
    EstadoTurno.CANCELADO -> R.string.estado_turno_cancelado
}

private fun LocalDate.aMillisUtc(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.aLocalDateUtc(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private val FORMATO_FECHA_CORTA: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
private val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
