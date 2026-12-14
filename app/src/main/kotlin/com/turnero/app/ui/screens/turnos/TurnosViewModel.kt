package com.turnero.app.ui.screens.turnos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.R
import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.model.Cliente
import com.turnero.app.domain.model.TurnoConServicio
import com.turnero.app.domain.model.bloqueaHorario
import com.turnero.app.domain.usecase.ActualizarBloqueoUseCase
import com.turnero.app.domain.usecase.CrearBloqueoUseCase
import com.turnero.app.domain.usecase.EliminarBloqueoUseCase
import com.turnero.app.domain.usecase.ObtenerAgendaDiaUseCase
import com.turnero.app.domain.usecase.ObtenerBloqueosDelDiaUseCase
import com.turnero.app.domain.usecase.ObtenerClientesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

/**
 * Hub de turnos: la grilla de 15 horas agendables más los bloqueos del día.
 *
 * `TurnoConFila` enriquece el `Turno` de dominio con la fila de la grilla en la que
 * arranca, cuántas celdas ocupa y las horas reales de inicio y fin (la de fin puede ser
 * distinta de la hora de la fila siguiente). Un turno ancla a la hora exacta y un servicio
 * de más de 60 minutos ocupa varias celdas apiladas.
 *
 * `BloqueoConFila` hace lo mismo con los bloqueos, **recortados a la ventana visible**
 * `[08:00, 23:00)`: un bloqueo que empezó ayer empieza en la fila 0 y uno que termina
 * mañana llega a la última. El rango completo se conserva aparte para el diálogo de
 * edición.
 */
@HiltViewModel
class TurnosViewModel @Inject constructor(
    private val obtenerAgendaDia: ObtenerAgendaDiaUseCase,
    private val obtenerBloqueosDelDia: ObtenerBloqueosDelDiaUseCase,
    private val obtenerClientes: ObtenerClientesUseCase,
    private val crearBloqueoUseCase: CrearBloqueoUseCase,
    private val actualizarBloqueoUseCase: ActualizarBloqueoUseCase,
    private val eliminarBloqueoUseCase: EliminarBloqueoUseCase,
    private val zonaHoraria: ZonaHorariaProvider,
    private val clock: ClockProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TurnosUiState(
            fecha = clock.now().atZone(zonaHoraria.zona()).toLocalDate(),
        ),
    )
    val uiState: StateFlow<TurnosUiState> = _uiState.asStateFlow()

    /** La carga de un día se cancela antes de abrir la del siguiente. */
    private var cargaJob: Job? = null

    init {
        cargar()
    }

    fun irDiaSiguiente() {
        _uiState.update { it.copy(fecha = it.fecha.plusDays(1), cargando = true) }
        cargar()
    }

    fun irDiaAnterior() {
        _uiState.update { it.copy(fecha = it.fecha.minusDays(1), cargando = true) }
        cargar()
    }

    /**
     * Suscribe la agenda del día (turnos con servicio resuelto), los bloqueos y el catálogo
     * de clientes, y arma las celdas.
     *
     * El servicio **no** se cruza contra el catálogo vivo: lo trae la proyección del
     * repositorio, que no filtra `servicios.deletedAt` (ver `TurnoConServicio`). El nombre
     * del cliente sí sale del catálogo vivo, que es lo que el usuario pidió.
     *
     * La colección anterior se cancela: sin la cancelación, cada cambio de día dejaría un
     * `combine` vivo empujando los turnos del día viejo cuando cualquiera de las fuentes
     * re-emitiera, y la grilla mostraría datos de ayer bajo la fecha de hoy.
     */
    private fun cargar() {
        cargaJob?.cancel()
        cargaJob = viewModelScope.launch {
            val fecha = _uiState.value.fecha
            val zona = zonaHoraria.zona()
            combine(
                obtenerAgendaDia(fecha),
                obtenerBloqueosDelDia(fecha),
                obtenerClientes(),
            ) { turnos, bloqueos, clientes ->
                val clientesMap = clientes.associateBy { it.id }
                val turnosConFila = turnos.mapNotNull { conServicio ->
                    conServicio.toConFila(clientesMap, zona)
                }.sortedBy { it.turno.inicio }
                val bloqueosConFila = bloqueos
                    .mapNotNull { it.toConFila(fecha, zona) }
                    .sortedBy { it.bloqueo.inicio }

                Triple(
                    turnosConFila,
                    bloqueosConFila,
                    proximaHoraLibre(fecha, turnosConFila, bloqueosConFila, clock.now(), zona),
                )
            }.catch {
                // `catch` es terminal: si no se limpiaran las listas, la grilla pintaria los
                // datos del dia anterior bajo la fecha nueva. Ademas el error va a
                // `errorCargaRes`, que no lo borra el snackbar, para que quede el cartel con
                // "Reintentar" en vez de 15 horas falsamente libres.
                _uiState.update {
                    it.copy(
                        cargando = false,
                        turnos = emptyList(),
                        bloqueos = emptyList(),
                        proximaHoraLibre = null,
                        errorCargaRes = R.string.error_generico,
                    )
                }
            }.collect { (turnos, bloqueos, proxima) ->
                _uiState.update {
                    it.copy(
                        turnos = turnos,
                        bloqueos = bloqueos,
                        proximaHoraLibre = proxima,
                        cargando = false,
                        errorCargaRes = null,
                    )
                }
            }
        }
    }

    /**
     * Vuelve a leer la agenda tras un error de carga.
     *
     * Único camino de salida de [TurnosUiState.errorCargaRes]: el `catch` que lo llena es
     * terminal, así que sin esto la pantalla no se recupera salvo recreándola.
     */
    fun reintentar() {
        _uiState.update { it.copy(cargando = true, errorCargaRes = null) }
        cargar()
    }

    fun abrirNuevoBloqueo(hora: LocalTime) {
        _uiState.update { it.copy(dialogo = DialogoBloqueo.Nuevo(hora)) }
    }

    fun abrirEdicionBloqueo(bloqueo: BloqueoConFila) {
        _uiState.update { it.copy(dialogo = DialogoBloqueo.Editar(bloqueo)) }
    }

    /** Cierra el diálogo. Ignorado mientras hay una escritura en curso. */
    fun descartarDialogo() {
        _uiState.update { if (it.dialogo?.guardando == true) it else it.copy(dialogo = null) }
    }

    /**
     * Alta o edición del bloqueo del diálogo abierto, según su tipo.
     *
     * Si la escritura falla, el diálogo **no** se cierra: queda abierto con el error inline,
     * para no perder lo que el usuario cargó.
     */
    fun guardarBloqueo(
        inicioFecha: LocalDate,
        inicioHora: LocalTime,
        finFecha: LocalDate,
        finHora: LocalTime,
        motivo: String?,
    ) = escribir { dialogo ->
        when (dialogo) {
            is DialogoBloqueo.Nuevo -> crearBloqueoUseCase(inicioFecha, inicioHora, finFecha, finHora, motivo)
                .map { }

            is DialogoBloqueo.Editar -> actualizarBloqueoUseCase(
                dialogo.bloqueo.bloqueo.id,
                inicioFecha,
                inicioHora,
                finFecha,
                finHora,
                motivo,
            )
        }
    }

    /** Baja del bloqueo del diálogo de edición abierto. */
    fun eliminarBloqueo() = escribir { dialogo ->
        when (dialogo) {
            is DialogoBloqueo.Editar -> eliminarBloqueoUseCase(dialogo.bloqueo.bloqueo.id)
            // Un alta no tiene nada que borrar: la UI no ofrece el botón.
            is DialogoBloqueo.Nuevo -> Result.success(Unit)
        }
    }

    /**
     * Corre una escritura sobre el diálogo abierto, con guarda contra el doble toque.
     *
     * - Sin diálogo, o con otra escritura en curso, no hace nada: un segundo toque en
     *   "Guardar" no lanza otra escritura que fallaría con `SolapaConBloqueo` contra el
     *   bloqueo recién creado.
     * - El resultado se aplica solo si sigue abierto **el mismo** diálogo (identidad, no
     *   igualdad): una respuesta tardía nunca reabre un diálogo ya cerrado.
     */
    private fun escribir(operacion: suspend (DialogoBloqueo) -> Result<Unit>) {
        val abierto = _uiState.value.dialogo ?: return
        if (abierto.guardando) return
        val enCurso = abierto.conGuardando(true)
        _uiState.update { it.copy(dialogo = enCurso) }
        viewModelScope.launch {
            val resultado = operacion(enCurso)
            _uiState.update { estado ->
                if (estado.dialogo !== enCurso) {
                    estado
                } else {
                    estado.copy(
                        dialogo = resultado.fold(
                            onSuccess = { null },
                            onFailure = { abierto.conError(it.aErrorResBloqueo()) },
                        ),
                    )
                }
            }
        }
    }

    private fun DialogoBloqueo.conGuardando(guardando: Boolean): DialogoBloqueo = when (this) {
        is DialogoBloqueo.Nuevo -> copy(guardando = guardando, errorRes = null)
        is DialogoBloqueo.Editar -> copy(guardando = guardando, errorRes = null)
    }

    private fun DialogoBloqueo.conError(errorRes: Int): DialogoBloqueo = when (this) {
        is DialogoBloqueo.Nuevo -> copy(guardando = false, errorRes = errorRes)
        is DialogoBloqueo.Editar -> copy(guardando = false, errorRes = errorRes)
    }

    private fun TurnoConServicio.toConFila(
        clientes: Map<UUID, Cliente>,
        zona: ZoneId,
    ): TurnoConFila {
        val inicioLocal = turno.inicio.atZone(zona).toLocalTime()
        val finLocal = turno.inicio
            .plusSeconds(turno.duracionMin * 60L)
            .atZone(zona)
            .toLocalTime()
        return TurnoConFila(
            turno = turno,
            filaInicio = (inicioLocal.hour - HORA_INICIO.hour).coerceIn(0, TOTAL_FILAS - 1),
            filasOcupadas = (turno.duracionMin + 59) / 60,
            clienteNombre = clientes[turno.clienteId]?.nombre.orEmpty(),
            servicioNombre = servicioNombre,
            servicioColor = servicioColor,
            horaInicio = inicioLocal,
            horaFin = finLocal,
        )
    }

    /**
     * Recorta el bloqueo a la ventana visible y calcula su posición en la grilla.
     *
     * Devuelve `null` si no queda nada visible: un bloqueo que termina justo en 08:00 no
     * ocupa ninguna fila del día visible.
     */
    private fun Bloqueo.toConFila(fecha: LocalDate, zona: ZoneId): BloqueoConFila? {
        val desdeVentana = fecha.atTime(HORA_INICIO).atZone(zona).toInstant()
        val hastaVentana = fecha.atTime(HORA_FIN).atZone(zona).toInstant()
        val inicioVisible = if (inicio.isAfter(desdeVentana)) inicio else desdeVentana
        val finVisible = if (fin.isBefore(hastaVentana)) fin else hastaVentana
        if (!finVisible.isAfter(inicioVisible)) return null

        val minutos = Duration.between(desdeVentana, inicioVisible).toMinutes()
        val filaInicio = (minutos / 60).toInt().coerceIn(0, TOTAL_FILAS - 1)
        val filas = ((Duration.between(inicioVisible, finVisible).toMinutes() + 59) / 60)
            .toInt()
            .coerceAtLeast(1)
        val inicioLocal = inicio.atZone(zona)
        val finLocal = fin.atZone(zona)
        return BloqueoConFila(
            bloqueo = this,
            filaInicio = filaInicio,
            filasOcupadas = filas.coerceAtMost(TOTAL_FILAS - filaInicio),
            fechaInicio = inicioLocal.toLocalDate(),
            horaInicio = inicioLocal.toLocalTime(),
            fechaFin = finLocal.toLocalDate(),
            horaFin = finLocal.toLocalTime(),
        )
    }

    /**
     * Primera hora del día visible que no está ocupada por un turno bloqueante ni por un
     * bloqueo, y que no quedó en el pasado.
     *
     * No hay reloj que avance solo: se recalcula cuando cambia la agenda o el día. Queda
     * anotado como deuda menor (ver spec §8).
     */
    private fun proximaHoraLibre(
        fecha: LocalDate,
        turnos: List<TurnoConFila>,
        bloqueos: List<BloqueoConFila>,
        ahora: Instant,
        zona: ZoneId,
    ): LocalTime? {
        val ocupadas = mutableSetOf<Int>()
        turnos.filter { bloqueaHorario(it.turno.estado) }.forEach { turno ->
            repeat(turno.filasOcupadas) { ocupadas += turno.filaInicio + it }
        }
        bloqueos.forEach { bloqueo ->
            repeat(bloqueo.filasOcupadas) { ocupadas += bloqueo.filaInicio + it }
        }
        return (0 until TOTAL_FILAS)
            .map { fila -> HORA_INICIO.plusHours(fila.toLong()) }
            .firstOrNull { hora ->
                val fila = hora.hour - HORA_INICIO.hour
                fila !in ocupadas &&
                    !fecha.atTime(hora).atZone(zona).toInstant().isBefore(ahora)
            }
    }

    companion object {
        private val HORA_INICIO = LocalTime.of(8, 0)

        /** Fin exclusivo de la ventana: las 23:00 cubren la última fila, las 22:00. */
        private val HORA_FIN = LocalTime.of(23, 0)
        private const val TOTAL_FILAS = 15
    }
}
