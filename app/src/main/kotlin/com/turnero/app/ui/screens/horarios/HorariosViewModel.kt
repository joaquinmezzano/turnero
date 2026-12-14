package com.turnero.app.ui.screens.horarios

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.R
import com.turnero.app.domain.model.HorarioSemanal
import com.turnero.app.domain.model.VENTANA_POR_DEFECTO
import com.turnero.app.domain.usecase.GuardarHorarioAtencionUseCase
import com.turnero.app.domain.usecase.ObtenerHorarioSemanalUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject

/**
 * ViewModel de la pantalla de horarios de atención.
 *
 * Solo invoca use cases. **Cada cambio se guarda al momento**, por fila: no hay un "Guardar"
 * global. La fila muestra siempre lo que hay en la base (la emisión del `Flow`); si un
 * guardado falla, el valor no cambia y el error queda inline en la fila de ese día.
 */
@HiltViewModel
class HorariosViewModel @Inject constructor(
    private val obtenerHorarioSemanal: ObtenerHorarioSemanalUseCase,
    private val guardarHorario: GuardarHorarioAtencionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HorariosUiState())
    val uiState: StateFlow<HorariosUiState> = _uiState.asStateFlow()

    private val escrituras = Mutex()

    private var lectura: Job? = null

    init {
        observar()
    }

    private fun observar() {
        lectura?.cancel()
        lectura = viewModelScope.launch {
            obtenerHorarioSemanal()
                .catch {
                    _uiState.update { it.copy(cargando = false, errorCargaRes = R.string.horarios_error_carga) }
                }
                .collect { semana ->
                    _uiState.update {
                        it.copy(dias = diasDe(semana), cargando = false, errorCargaRes = null)
                    }
                }
        }
    }

    /** Vuelve a leer tras un error de carga. Único camino de salida de `errorCargaRes`. */
    fun reintentar() {
        _uiState.update { it.copy(cargando = true, errorCargaRes = null) }
        observar()
    }

    fun cambiarAbierto(dia: DayOfWeek, abierto: Boolean) = guardar(dia) { it.copy(abierto = abierto) }

    /**
     * Si la apertura nueva no deja al menos una hora antes del cierre, el cierre se corre a
     * `apertura + 1h`: elegir "abre 14" en un día de 9 a 12 es "abrir a las 14", no un error.
     */
    fun cambiarInicio(dia: DayOfWeek, hora: LocalTime) = guardar(dia) {
        if (hora.isBefore(it.horaFin)) it.copy(horaInicio = hora) else it.copy(horaInicio = hora, horaFin = hora.plusHours(1))
    }

    fun cambiarFin(dia: DayOfWeek, hora: LocalTime) = guardar(dia) { it.copy(horaFin = hora) }

    /**
     * Aplica el cambio de forma optimista y serializa las escrituras.
     *
     * Sin el estado optimista, dos cambios seguidos del mismo día antes de que Room re-emita
     * partirían de la misma base y el segundo pisaría al primero. El `Mutex` además ordena
     * los resultados: un error viejo nunca pisa el éxito de un guardado posterior. Si la
     * escritura falla, la fila vuelve a lo que había, salvo que otro cambio ya la reemplazó.
     */
    private fun guardar(dia: DayOfWeek, cambio: (HorarioDiaUi) -> HorarioDiaUi) {
        val actual = _uiState.value.dias.firstOrNull { it.dia == dia } ?: return
        val nuevo = cambio(actual)
        _uiState.update { estado -> estado.copy(dias = estado.dias.map { if (it.dia == dia) nuevo else it }) }
        viewModelScope.launch {
            escrituras.withLock {
                val resultado = guardarHorario(nuevo.dia, nuevo.abierto, nuevo.horaInicio, nuevo.horaFin)
                _uiState.update { estado ->
                    resultado.fold(
                        onSuccess = { estado.copy(errores = estado.errores - dia) },
                        onFailure = { error ->
                            estado.copy(
                                errores = estado.errores + (dia to error.aErrorResHorario()),
                                dias = estado.dias.map { if (it === nuevo) actual else it },
                            )
                        },
                    )
                }
            }
        }
    }

    private fun diasDe(semana: HorarioSemanal): List<HorarioDiaUi> = DayOfWeek.entries.map { dia ->
        val guardado = semana.horario(dia)
        if (guardado != null) {
            HorarioDiaUi(dia, guardado.abierto, guardado.horaInicio, guardado.horaFin)
        } else {
            HorarioDiaUi(
                dia = dia,
                abierto = true,
                horaInicio = VENTANA_POR_DEFECTO.desde,
                horaFin = VENTANA_POR_DEFECTO.hasta.plusHours(1),
            )
        }
    }
}
