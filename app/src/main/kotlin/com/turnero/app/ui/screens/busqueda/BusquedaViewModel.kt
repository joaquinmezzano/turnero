package com.turnero.app.ui.screens.busqueda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.R
import com.turnero.app.domain.busqueda.BuscarTurnosUseCase
import com.turnero.app.domain.busqueda.FiltroTurnos
import com.turnero.app.domain.busqueda.PeriodoBusqueda
import com.turnero.app.domain.busqueda.TurnoEncontrado
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.domain.usecase.ObtenerServiciosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * Búsqueda de turnos. Solo invoca use cases.
 *
 * Cada cambio del filtro relanza la consulta con `flatMapLatest`: la anterior se cancela, así
 * que escribir rápido no acumula consultas vivas ni deja que una respuesta vieja pise a una
 * nueva. Un fallo se atrapa **dentro** del `flatMapLatest` para que el siguiente cambio de
 * filtro vuelva a intentar en vez de dejar la pantalla muerta.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BusquedaViewModel @Inject constructor(
    private val buscarTurnos: BuscarTurnosUseCase,
    private val obtenerServicios: ObtenerServiciosUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusquedaUiState())
    val uiState: StateFlow<BusquedaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Sin catálogo se puede buscar igual: el selector de servicio queda vacío.
            obtenerServicios()
                .catch { emit(emptyList()) }
                .collect { servicios -> _uiState.update { it.copy(servicios = servicios) } }
        }
        viewModelScope.launch {
            _uiState
                .map { it.filtro }
                .distinctUntilChanged()
                .flatMapLatest { filtro -> resultadosDe(filtro) }
                .collect { resultado ->
                    _uiState.update {
                        resultado.fold(
                            onSuccess = { lista -> it.copy(resultados = lista, cargando = false, errorRes = null) },
                            onFailure = { _ -> it.copy(cargando = false, errorRes = R.string.busqueda_error) },
                        )
                    }
                }
        }
    }

    private fun resultadosDe(filtro: FiltroTurnos): Flow<Result<List<TurnoEncontrado>>> =
        buscarTurnos(filtro)
            .map { Result.success(it) }
            .catch { emit(Result.failure(it)) }

    fun cambiarTexto(texto: String) = actualizarFiltro { it.copy(texto = texto) }

    fun cambiarPeriodo(periodo: PeriodoBusqueda) = actualizarFiltro { it.copy(periodo = periodo) }

    fun cambiarServicio(servicioId: UUID?) = actualizarFiltro { it.copy(servicioId = servicioId) }

    fun alternarEstado(estado: EstadoTurno) = actualizarFiltro {
        it.copy(estados = if (estado in it.estados) it.estados - estado else it.estados + estado)
    }

    fun limpiarFiltros() = actualizarFiltro { FiltroTurnos() }

    private fun actualizarFiltro(cambio: (FiltroTurnos) -> FiltroTurnos) {
        _uiState.update { it.copy(filtro = cambio(it.filtro)) }
    }
}
