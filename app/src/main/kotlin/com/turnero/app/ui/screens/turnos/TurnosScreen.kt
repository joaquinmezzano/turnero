package com.turnero.app.ui.screens.turnos

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.turnero.app.core.notification.notificacionesPermitidas
import com.turnero.app.core.notification.requierePermisoNotificaciones
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turnero.app.R
import com.turnero.app.ui.components.localeActual
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.ui.theme.contenidoSobreServicio
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun TurnosRoute(
    onAbrirServicios: () -> Unit,
    onAbrirHorarios: () -> Unit,
    onAbrirAjustes: () -> Unit,
    onAbrirTurnoDetalle: (UUID) -> Unit,
    onCrearTurno: (LocalDate, LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TurnosViewModel = hiltViewModel(),
    permisoViewModel: PermisoNotificacionesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PedirPermisoNotificacionesUnaVez(permisoViewModel)

    // "Atrás" desde un día abierto desde el resumen vuelve a la semana o al mes de origen,
    // en vez de salir de la pantalla.
    BackHandler(enabled = uiState.vista == VistaAgenda.DIA && uiState.vistaOrigen != null) {
        viewModel.volverAlResumen()
    }

    TurnosScreen(
        uiState = uiState,
        onPeriodoAnterior = { viewModel.irPeriodoAnterior() },
        onPeriodoSiguiente = { viewModel.irPeriodoSiguiente() },
        onCambiarVista = { viewModel.cambiarVista(it) },
        onAbrirDia = { viewModel.abrirDia(it) },
        onAbrirServicios = onAbrirServicios,
        onAbrirHorarios = onAbrirHorarios,
        onAbrirAjustes = onAbrirAjustes,
        onAbrirTurnoDetalle = onAbrirTurnoDetalle,
        onCrearTurno = onCrearTurno,
        onBloquearHora = { viewModel.abrirNuevoBloqueo(it) },
        onEditarBloqueo = { viewModel.abrirEdicionBloqueo(it) },
        onReintentar = { viewModel.reintentar() },
        modifier = modifier,
    )

    // El estado del diálogo (y su error y la guarda de escritura) vive en el ViewModel:
    // sobrevive a la rotación y la escritura no se cancela con la composición.
    when (val dialogo = uiState.dialogo) {
        null -> Unit

        is DialogoBloqueo.Nuevo -> BloqueoEditorDialog(
            bloqueo = null,
            fechaInicial = uiState.fecha,
            horaInicial = dialogo.hora,
            errorRes = dialogo.errorRes,
            guardando = dialogo.guardando,
            onGuardar = viewModel::guardarBloqueo,
            onEliminar = {},
            onDescartar = { viewModel.descartarDialogo() },
        )

        is DialogoBloqueo.Editar -> BloqueoEditorDialog(
            bloqueo = dialogo.bloqueo,
            fechaInicial = uiState.fecha,
            horaInicial = dialogo.bloqueo.horaInicio,
            errorRes = dialogo.errorRes,
            guardando = dialogo.guardando,
            onGuardar = viewModel::guardarBloqueo,
            onEliminar = { viewModel.eliminarBloqueo() },
            onDescartar = { viewModel.descartarDialogo() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TurnosScreen(
    uiState: TurnosUiState,
    onPeriodoAnterior: () -> Unit,
    onPeriodoSiguiente: () -> Unit,
    onCambiarVista: (VistaAgenda) -> Unit,
    onAbrirDia: (LocalDate) -> Unit,
    onAbrirServicios: () -> Unit,
    onAbrirHorarios: () -> Unit,
    onAbrirAjustes: () -> Unit,
    onAbrirTurnoDetalle: (UUID) -> Unit,
    onCrearTurno: (LocalDate, LocalTime) -> Unit,
    onBloquearHora: (LocalTime) -> Unit,
    onEditarBloqueo: (BloqueoConFila) -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column {
                BarraSuperior(
                    uiState = uiState,
                    onPeriodoAnterior = onPeriodoAnterior,
                    onPeriodoSiguiente = onPeriodoSiguiente,
                    onAbrirServicios = onAbrirServicios,
                    onAbrirHorarios = onAbrirHorarios,
                    onAbrirAjustes = onAbrirAjustes,
                )
                SelectorVista(vista = uiState.vista, onCambiarVista = onCambiarVista)
            }
        },
        floatingActionButton = {
            // Semana y mes son resúmenes: se crea entrando al día.
            if (uiState.vista == VistaAgenda.DIA) {
                BotonCrearTurno(
                    proximaHoraLibre = uiState.proximaHoraLibre,
                    onCrear = { hora -> onCrearTurno(uiState.fecha, hora) },
                )
            }
        },
        // Los insets ya los consumio el `Scaffold` de `TurneroNavGraph` (ver su KDoc): este
        // Scaffold interno no los vuelve a pedir.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val sinContenido = when (uiState.vista) {
            VistaAgenda.DIA -> uiState.turnos.isEmpty() && uiState.bloqueos.isEmpty()
            VistaAgenda.SEMANA, VistaAgenda.MES -> uiState.resumen.isEmpty()
        }
        when {
            // Mientras carga el período nuevo no se pinta el anterior con la fecha nueva: el
            // `cargando` se respeta y se muestra un indicador.
            uiState.cargando -> EstadoCargando(padding)

            // Error de lectura sin datos: ni la grilla puede caer en "15 horas libres" ni el
            // resumen en "semana libre", que serían afirmaciones falsas. Consulta
            // `errorCargaRes`, que el snackbar no borra, para que quede el cartel con
            // "Reintentar".
            uiState.errorCargaRes != null && sinContenido -> EstadoError(padding, onReintentar)

            uiState.vista == VistaAgenda.SEMANA -> SemanaResumen(
                resumen = uiState.resumen,
                hoy = uiState.hoy,
                contentPadding = padding,
                onAbrirDia = onAbrirDia,
            )

            uiState.vista == VistaAgenda.MES -> MesCalendario(
                fecha = uiState.fecha,
                resumen = uiState.resumen,
                hoy = uiState.hoy,
                contentPadding = padding,
                onAbrirDia = onAbrirDia,
            )

            // Día cerrado sin turnos: no hay filas que pintar. Un turno agendado antes de
            // cerrar el día hace que se vea la grilla igual, con sus filas fuera de horario.
            uiState.cerrado && uiState.turnos.isEmpty() -> EstadoCerrado(padding, onAbrirHorarios)

            else -> GrillaTurnos(
                uiState = uiState,
                contentPadding = padding,
                onAbrirTurnoDetalle = onAbrirTurnoDetalle,
                onCrearTurno = onCrearTurno,
                onBloquearHora = onBloquearHora,
                onEditarBloqueo = onEditarBloqueo,
            )
        }
    }
}

/**
 * Pide `POST_NOTIFICATIONS` la primera vez que se entra a la agenda (API 33+), para que los
 * recordatorios funcionen sin que el usuario tenga que encontrar Ajustes. Se marca como
 * pedido **antes** de lanzar: si el usuario descarta el diálogo, no se insiste.
 */
@Composable
private fun PedirPermisoNotificacionesUnaVez(permisoViewModel: PermisoNotificacionesViewModel) {
    val debePedir by permisoViewModel.debePedir.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(debePedir) {
        if (debePedir && requierePermisoNotificaciones()) {
            permisoViewModel.marcarPedido()
            if (!context.notificacionesPermitidas()) {
                pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraSuperior(
    uiState: TurnosUiState,
    onPeriodoAnterior: () -> Unit,
    onPeriodoSiguiente: () -> Unit,
    onAbrirServicios: () -> Unit,
    onAbrirHorarios: () -> Unit,
    onAbrirAjustes: () -> Unit,
) {
    var menuAbierto by remember { mutableStateOf(false) }
    val (anteriorDesc, siguienteDesc) = when (uiState.vista) {
        VistaAgenda.DIA -> R.string.turnos_anterior_desc to R.string.turnos_siguiente_desc
        VistaAgenda.SEMANA -> R.string.turnos_semana_anterior_desc to R.string.turnos_semana_siguiente_desc
        VistaAgenda.MES -> R.string.turnos_mes_anterior_desc to R.string.turnos_mes_siguiente_desc
    }
    TopAppBar(
        title = { Text(text = tituloDe(uiState.vista, uiState.fecha)) },
        navigationIcon = {
            IconButton(onClick = onPeriodoAnterior) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(anteriorDesc),
                )
            }
        },
        actions = {
            IconButton(onClick = onPeriodoSiguiente) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(siguienteDesc),
                )
            }
            Box {
                IconButton(onClick = { menuAbierto = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.turnos_menu_desc),
                    )
                }
                DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.turnos_menu_servicios)) },
                        onClick = {
                            menuAbierto = false
                            onAbrirServicios()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.turnos_menu_horarios)) },
                        onClick = {
                            menuAbierto = false
                            onAbrirHorarios()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.turnos_menu_ajustes)) },
                        onClick = {
                            menuAbierto = false
                            onAbrirAjustes()
                        },
                    )
                }
            }
        },
    )
}

/**
 * Título del período visible.
 *
 * - Día: `14/12/2026`.
 * - Semana: `14 – 20 dic 2026`; si cruza de mes, `29 dic – 4 ene 2027`.
 * - Mes: `diciembre 2026`.
 *
 * Los nombres de mes salen de `DateTimeFormatter` con el `Locale` del dispositivo; el
 * separador del rango, de `strings.xml`.
 */
@Composable
private fun tituloDe(vista: VistaAgenda, fecha: LocalDate): String {
    val locale = localeActual()
    return when (vista) {
        VistaAgenda.DIA -> fecha.format(FORMATO_FECHA)
        VistaAgenda.SEMANA -> {
            val (lunes, domingo) = periodoDe(vista, fecha)
            val patronInicio = if (lunes.month == domingo.month) "d" else "d MMM"
            stringResource(
                R.string.turnos_titulo_rango,
                lunes.format(DateTimeFormatter.ofPattern(patronInicio, locale)),
                domingo.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)),
            )
        }
        VistaAgenda.MES -> fecha.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorVista(vista: VistaAgenda, onCambiarVista: (VistaAgenda) -> Unit) {
    val opciones = VistaAgenda.entries
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        opciones.forEachIndexed { indice, opcion ->
            SegmentedButton(
                selected = vista == opcion,
                onClick = { onCambiarVista(opcion) },
                shape = SegmentedButtonDefaults.itemShape(index = indice, count = opciones.size),
            ) {
                Text(stringResource(opcion.etiqueta()))
            }
        }
    }
}

@StringRes
private fun VistaAgenda.etiqueta(): Int = when (this) {
    VistaAgenda.DIA -> R.string.turnos_vista_dia
    VistaAgenda.SEMANA -> R.string.turnos_vista_semana
    VistaAgenda.MES -> R.string.turnos_vista_mes
}

@Composable
private fun BotonCrearTurno(proximaHoraLibre: LocalTime?, onCrear: (LocalTime) -> Unit) {
    FloatingActionButton(
        onClick = {
            // El guard es defensivo: con la hora nula el botón se ve deshabilitado.
            proximaHoraLibre?.let(onCrear)
        },
        containerColor = if (proximaHoraLibre != null) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (proximaHoraLibre != null) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.semantics {
            if (proximaHoraLibre == null) disabled()
        },
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = stringResource(R.string.turnos_fab_desc),
        )
    }
}

@Composable
private fun EstadoCargando(contentPadding: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

/**
 * Estado de error de carga con salida.
 *
 * El botón no es decorativo: el `catch` que llena este estado es terminal, así que sin
 * [onReintentar] la pantalla no se recupera salvo recreándola a mano. Se pinta en lugar de
 * la grilla porque una grilla vacía afirmaría "no hay turnos" y eso sería mentira.
 */
@Composable
private fun EstadoError(contentPadding: PaddingValues, onReintentar: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.turnos_error_carga),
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

/** Día cerrado y sin turnos: cartel con salida directa a la pantalla de horarios. */
@Composable
private fun EstadoCerrado(contentPadding: PaddingValues, onAbrirHorarios: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.turnos_dia_cerrado),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.turnos_dia_cerrado_detalle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onAbrirHorarios) {
                Text(stringResource(R.string.turnos_editar_horarios))
            }
        }
    }
}

@Composable
private fun GrillaTurnos(
    uiState: TurnosUiState,
    contentPadding: PaddingValues,
    onAbrirTurnoDetalle: (UUID) -> Unit,
    onCrearTurno: (LocalDate, LocalTime) -> Unit,
    onBloquearHora: (LocalTime) -> Unit,
    onEditarBloqueo: (BloqueoConFila) -> Unit,
) {
    // `construirGrilla` fusiona las celdas: las filas cubiertas por un turno o un bloqueo de
    // varias celdas no existen en la lista, así que nunca pueden ofrecerse como libres. La
    // clave del remember incluye los bloqueos: sin eso, un alta o una baja no refresca.
    val celdas = remember(
        uiState.turnos,
        uiState.bloqueos,
        uiState.totalFilas,
        uiState.horaInicioGrilla,
        uiState.filasFueraDeHorario,
    ) {
        construirGrilla(
            turnos = uiState.turnos,
            bloqueos = uiState.bloqueos,
            totalFilas = uiState.totalFilas,
            horaInicio = uiState.horaInicioGrilla,
            filasFueraDeHorario = uiState.filasFueraDeHorario,
        )
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(celdas, key = { it.fila }) { celda ->
            when {
                celda.libre && celda.fueraDeHorario -> CeldaFueraDeHorario(celda = celda)

                celda.libre -> CeldaLibre(
                    celda = celda,
                    fecha = uiState.fecha,
                    onCrearTurno = onCrearTurno,
                    onBloquearHora = onBloquearHora,
                )

                celda.turnos.isEmpty() -> CeldaBloqueada(
                    celda = celda,
                    onEditarBloqueo = onEditarBloqueo,
                )

                else -> CeldaConContenido(
                    celda = celda,
                    onAbrirTurnoDetalle = onAbrirTurnoDetalle,
                    onEditarBloqueo = onEditarBloqueo,
                )
            }
        }
    }
}

@Composable
private fun CeldaLibre(
    celda: CeldaGrilla,
    fecha: LocalDate,
    onCrearTurno: (LocalDate, LocalTime) -> Unit,
    onBloquearHora: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuAbierto by remember { mutableStateOf(false) }
    val horaTexto = celda.hora.format(FORMATO_HORA)
    // Rótulo de la acción, no del nodo: el texto mergeado ("10:00") ya es la etiqueta, y
    // un `contentDescription` propio en el mismo nodo mergeado haría que TalkBack anuncie
    // los dos (doble lectura). El rótulo de acción reemplaza el genérico "double tap".
    val rotuloAccion = stringResource(R.string.turnos_celda_libre_menu_desc, horaTexto)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ALTO_FILA)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClickLabel = rotuloAccion) { menuAbierto = true }
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = stringResource(R.string.turnos_hora_libre, horaTexto),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp),
            style = MaterialTheme.typography.bodySmall,
        )
        DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.turnos_celda_crear_turno)) },
                onClick = {
                    menuAbierto = false
                    onCrearTurno(fecha, celda.hora)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.turnos_celda_bloquear)) },
                onClick = {
                    menuAbierto = false
                    onBloquearHora(celda.hora)
                },
            )
        }
    }
}

/**
 * Fila libre fuera del horario de atención: existe solo porque hay turnos fuera de horario
 * ese día. Atenuada y sin menú: no se ofrece crear ni bloquear donde no se atiende.
 */
@Composable
private fun CeldaFueraDeHorario(celda: CeldaGrilla, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ALTO_FILA)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = stringResource(R.string.turnos_hora_fuera_de_horario, celda.hora.format(FORMATO_HORA)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CeldaBloqueada(
    celda: CeldaGrilla,
    onEditarBloqueo: (BloqueoConFila) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bloqueo = celda.bloqueos.first()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_FILA * celda.filasOcupadas)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .clickable(onClickLabel = bloqueo.rotuloAccion()) { onEditarBloqueo(bloqueo) }
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = bloqueo.texto(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CeldaConContenido(
    celda: CeldaGrilla,
    onAbrirTurnoDetalle: (UUID) -> Unit,
    onEditarBloqueo: (BloqueoConFila) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Bloqueos y turnos se pintan lado a lado, cada uno como un target propio. La celda
    // puede tener bloqueo y turno a la vez solo cuando el turno es `AUSENTE`/`CANCELADO`.
    // No se pinta el bloqueo de fondo con los turnos encima: los chips (`weight(1f)`)
    // cubrían todo el ancho y el bloqueo quedaba sin superficie tocable.
    //
    // La altura es un mínimo (N * 48dp), no una altura fija: con `fontScale` alto el texto
    // necesita más que esos 48dp. `heightIn(min=...)` deja crecer la celda.
    Row(
        modifier = modifier
            .fillMaxWidth()
            // `heightIn` antes que `IntrinsicSize.Min`: así el mínimo de N filas se respeta y
            // el bloqueo (`fillMaxHeight`) acompaña la altura real de los chips.
            .heightIn(min = ALTO_FILA * celda.filasOcupadas)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        celda.bloqueos.forEach { bloqueo ->
            key(bloqueo.bloqueo.id) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline)
                        .clickable(onClickLabel = bloqueo.rotuloAccion()) { onEditarBloqueo(bloqueo) }
                        .semantics(mergeDescendants = true) {},
                ) {
                    Text(
                        text = bloqueo.texto(),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        celda.turnos.forEach { conFila ->
            key(conFila.turno.id) {
                TurnoChip(
                    conFila = conFila,
                    onAbrirTurnoDetalle = onAbrirTurnoDetalle,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(
                            min = ALTO_FILA * conFila.filasOcupadas.coerceAtMost(celda.filasOcupadas),
                        ),
                )
            }
        }
    }
}

@Composable
private fun TurnoChip(
    conFila: TurnoConFila,
    onAbrirTurnoDetalle: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorFondo = conFila.servicioColor?.let { Color(it) }
        ?: MaterialTheme.colorScheme.surfaceVariant
    val colorContenido = if (conFila.servicioColor != null) {
        contenidoSobreServicio(conFila.servicioColor)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val horaInicio = conFila.horaInicio.format(FORMATO_HORA)
    val horaFin = conFila.horaFin.format(FORMATO_HORA)
    // Rótulo de la acción, no del nodo: el texto mergeado (horas · cliente, servicio ·
    // estado) ya es la etiqueta completa, y un `contentDescription` propio en el mismo
    // nodo mergeado haría que TalkBack anuncie los dos (doble lectura).
    val rotuloAccion = stringResource(R.string.turnos_celda_ocupada_desc, conFila.clienteNombre, horaInicio)
    Card(
        modifier = modifier
            .clickable(onClickLabel = rotuloAccion) { onAbrirTurnoDetalle(conFila.turno.id) }
            .semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(
            containerColor = colorFondo,
            contentColor = colorContenido,
        ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = stringResource(
                    R.string.turnos_turno_ocupado,
                    horaInicio,
                    horaFin,
                    conFila.clienteNombre,
                ),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.turnos_turno_servicio_estado,
                    conFila.servicioNombre,
                    stringResource(conFila.turno.estado.aNombreEstado()),
                ),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BloqueoConFila.texto(): String =
    bloqueo.motivo ?: stringResource(R.string.turnos_bloqueado)

@Composable
private fun BloqueoConFila.rotuloAccion(): String = stringResource(
    R.string.turnos_bloqueo_editar_desc,
    fechaInicio.format(FORMATO_FECHA),
    horaInicio.format(FORMATO_HORA),
    fechaFin.format(FORMATO_FECHA),
    horaFin.format(FORMATO_HORA),
)

@StringRes
private fun EstadoTurno.aNombreEstado(): Int = when (this) {
    EstadoTurno.PENDIENTE -> R.string.estado_turno_pendiente
    EstadoTurno.CONFIRMADO -> R.string.estado_turno_confirmado
    EstadoTurno.ATENDIDO -> R.string.estado_turno_atendido
    EstadoTurno.AUSENTE -> R.string.estado_turno_ausente
    EstadoTurno.CANCELADO -> R.string.estado_turno_cancelado
}

private val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val ALTO_FILA = 48.dp
