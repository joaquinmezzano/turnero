package com.turnero.app.ui.screens.turnos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.R
import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.model.Cliente
import com.turnero.app.domain.model.Turno
import com.turnero.app.domain.model.TurnoConServicio
import com.turnero.app.domain.model.VENTANA_POR_DEFECTO
import com.turnero.app.domain.model.filasOcupadas
import com.turnero.app.domain.model.totalFilas
import com.turnero.app.domain.usecase.ActualizarBloqueoUseCase
import com.turnero.app.domain.usecase.CrearBloqueoUseCase
import com.turnero.app.domain.usecase.EliminarBloqueoUseCase
import com.turnero.app.domain.usecase.ObtenerAgendaDiaUseCase
import com.turnero.app.domain.usecase.ObtenerBloqueosDelDiaUseCase
import com.turnero.app.domain.usecase.ObtenerClientesUseCase
import com.turnero.app.domain.usecase.ObtenerOcupacionUseCase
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
 * Hub de turnos: la grilla de 15 horas agendables más los bloqueos del día, y los resúmenes
 * de ocupación de semana y mes ([VistaAgenda]).
 *
 * Un solo ViewModel para las tres vistas: es dueño de la fecha ancla y del `cargaJob`, así
 * que nunca hay dos colecciones vivas (la del día y la de un resumen).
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
    private val obtenerOcupacion: ObtenerOcupacionUseCase,
    private val crearBloqueoUseCase: CrearBloqueoUseCase,
    private val actualizarBloqueoUseCase: ActualizarBloqueoUseCase,
    private val eliminarBloqueoUseCase: EliminarBloqueoUseCase,
    private val zonaHoraria: ZonaHorariaProvider,
    private val clock: ClockProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TurnosUiState(
            fecha = hoy(),
            horasVentana = TOTAL_FILAS,
        ),
    )
    val uiState: StateFlow<TurnosUiState> = _uiState.asStateFlow()

    /** La carga anterior (día o resumen) se cancela antes de abrir la siguiente. */
    private var cargaJob: Job? = null

    init {
        cargar()
    }

    /** ±1 día, semana o mes según la vista activa. */
    fun irPeriodoSiguiente() = navegar { it.copy(fecha = desplazar(it.vista, it.fecha, 1)) }

    fun irPeriodoAnterior() = navegar { it.copy(fecha = desplazar(it.vista, it.fecha, -1)) }

    /** Cambia de vista conservando la fecha ancla. Elegir explícitamente una vista olvida el origen. */
    fun cambiarVista(vista: VistaAgenda) {
        val actual = _uiState.value
        if (actual.vista == vista && actual.vistaOrigen == null) return
        navegar { it.copy(vista = vista, vistaOrigen = null) }
    }

    /** Abre la agenda de [fecha] recordando desde qué resumen se llegó, para poder volver. */
    fun abrirDia(fecha: LocalDate) = navegar {
        it.copy(
            vista = VistaAgenda.DIA,
            fecha = fecha,
            vistaOrigen = it.vista.takeIf { vista -> vista != VistaAgenda.DIA },
        )
    }

    /**
     * Vuelve al resumen desde el que se abrió el día, **conservando la fecha**: se ve la
     * semana o el mes que contiene el día visible. Sin origen no hace nada.
     */
    fun volverAlResumen() {
        val origen = _uiState.value.vistaOrigen ?: return
        navegar { it.copy(vista = origen, vistaOrigen = null) }
    }

    /**
     * Aplica un cambio de vista o de fecha y recarga.
     *
     * Al cambiar de vista se limpia el contenido de la anterior (no se pinta la grilla de un
     * día bajo el título de un mes) y el diálogo de bloqueo se descarta si se sale de Día.
     */
    private fun navegar(cambio: (TurnosUiState) -> TurnosUiState) {
        _uiState.update { anterior ->
            val nuevo = cambio(anterior).copy(cargando = true)
            when {
                nuevo.vista == anterior.vista -> nuevo
                nuevo.vista == VistaAgenda.DIA -> nuevo.copy(resumen = emptyList())
                else -> nuevo.copy(
                    turnos = emptyList(),
                    bloqueos = emptyList(),
                    proximaHoraLibre = null,
                    dialogo = null,
                )
            }
        }
        cargar()
    }

    /** Colecciona lo que pide la vista activa, cancelando siempre la colección anterior. */
    private fun cargar() {
        cargaJob?.cancel()
        _uiState.update { it.copy(hoy = hoy()) }
        val estado = _uiState.value
        cargaJob = when (estado.vista) {
            VistaAgenda.DIA -> cargarDia(estado.fecha)
            VistaAgenda.SEMANA, VistaAgenda.MES -> cargarResumen(estado.vista, estado.fecha)
        }
    }

    /**
     * Ocupación de cada día del período.
     *
     * Un error deja `resumen` vacío **con** `errorCargaRes`: un resumen vacío sin error
     * afirmaría "semana libre", que sería mentira.
     */
    private fun cargarResumen(vista: VistaAgenda, fecha: LocalDate): Job = viewModelScope.launch {
        val (desde, hasta) = periodoDe(vista, fecha)
        obtenerOcupacion(desde, hasta)
            .catch { marcarErrorDeCarga() }
            .collect { resumen ->
                _uiState.update {
                    it.copy(resumen = resumen, cargando = false, errorCargaRes = null)
                }
            }
    }

    private fun marcarErrorDeCarga() {
        _uiState.update {
            it.copy(
                cargando = false,
                turnos = emptyList(),
                bloqueos = emptyList(),
                resumen = emptyList(),
                proximaHoraLibre = null,
                errorCargaRes = R.string.error_generico,
            )
        }
    }

    private fun hoy(): LocalDate = clock.now().atZone(zonaHoraria.zona()).toLocalDate()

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
    private fun cargarDia(fecha: LocalDate): Job = viewModelScope.launch {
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
                proximaHoraLibre(fecha, turnos.map { it.turno }, bloqueos, clock.now(), zona),
            )
        }.catch {
            // `catch` es terminal: si no se limpiaran las listas, la grilla pintaria los
            // datos del dia anterior bajo la fecha nueva. Ademas el error va a
            // `errorCargaRes`, que no lo borra el snackbar, para que quede el cartel con
            // "Reintentar" en vez de 15 horas falsamente libres.
            marcarErrorDeCarga()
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
     * Las filas ocupadas salen de [filasOcupadas], la misma regla de `domain` que usan los
     * resúmenes de semana y mes: la grilla y el resumen no pueden contradecirse.
     *
     * No hay reloj que avance solo: se recalcula cuando cambia la agenda o el día. Queda
     * anotado como deuda menor (ver spec §8).
     */
    private fun proximaHoraLibre(
        fecha: LocalDate,
        turnos: List<Turno>,
        bloqueos: List<Bloqueo>,
        ahora: Instant,
        zona: ZoneId,
    ): LocalTime? {
        val ocupadas = filasOcupadas(fecha, turnos, bloqueos, zona, VENTANA)
        return (0 until TOTAL_FILAS)
            .map { fila -> HORA_INICIO.plusHours(fila.toLong()) }
            .firstOrNull { hora ->
                val fila = hora.hour - HORA_INICIO.hour
                fila !in ocupadas &&
                    !fecha.atTime(hora).atZone(zona).toInstant().isBefore(ahora)
            }
    }

    companion object {
        /**
         * Ventana fija de la grilla. No se inyecta todavía: la grilla (`construirGrilla`) es
         * de 15 filas fijas hasta el Slice 6, que la reemplaza por el horario de cada día.
         */
        private val VENTANA = VENTANA_POR_DEFECTO
        private val HORA_INICIO: LocalTime = VENTANA.desde

        /** Fin exclusivo de la ventana: las 23:00 cubren la última fila, las 22:00. */
        private val HORA_FIN: LocalTime = VENTANA.hasta.plusHours(1)
        private val TOTAL_FILAS = VENTANA.totalFilas()
    }
}
