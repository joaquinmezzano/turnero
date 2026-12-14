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

    fun cambiarInicio(dia: DayOfWeek, hora: LocalTime) = guardar(dia) { it.copy(horaInicio = hora) }

    fun cambiarFin(dia: DayOfWeek, hora: LocalTime) = guardar(dia) { it.copy(horaFin = hora) }

    private fun guardar(dia: DayOfWeek, cambio: (HorarioDiaUi) -> HorarioDiaUi) {
        val actual = _uiState.value.dias.firstOrNull { it.dia == dia } ?: return
        val nuevo = cambio(actual)
        viewModelScope.launch {
            val resultado = guardarHorario(nuevo.dia, nuevo.abierto, nuevo.horaInicio, nuevo.horaFin)
            _uiState.update { estado ->
                estado.copy(
                    errores = resultado.fold(
                        onSuccess = { estado.errores - dia },
                        onFailure = { estado.errores + (dia to it.aErrorResHorario()) },
                    ),
                )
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
