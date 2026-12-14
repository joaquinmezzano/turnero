package com.turnero.app.ui.screens.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.R
import com.turnero.app.domain.recordatorio.Anticipacion
import com.turnero.app.domain.recordatorio.GuardarAnticipacionRecordatorioUseCase
import com.turnero.app.domain.recordatorio.ObtenerAnticipacionRecordatorioUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel de Ajustes. Solo invoca use cases.
 *
 * La anticipación mostrada es siempre la guardada (la emisión del `Flow`); no hay estado
 * optimista porque DataStore re-emite en milisegundos. Reprogramar las alarmas no es
 * responsabilidad de acá: `CoordinadorRecordatorios` observa la misma preferencia.
 */
@HiltViewModel
class AjustesViewModel @Inject constructor(
    private val obtenerAnticipacion: ObtenerAnticipacionRecordatorioUseCase,
    private val guardarAnticipacion: GuardarAnticipacionRecordatorioUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AjustesUiState())
    val uiState: StateFlow<AjustesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            obtenerAnticipacion()
                .catch { _uiState.update { it.copy(errorRes = R.string.ajustes_error_carga) } }
                .collect { anticipacion ->
                    _uiState.update { it.copy(anticipacion = anticipacion, errorRes = null) }
                }
        }
    }

    fun cambiarAnticipacion(anticipacion: Anticipacion) {
        viewModelScope.launch {
            guardarAnticipacion(anticipacion).onFailure {
                _uiState.update { it.copy(errorRes = R.string.ajustes_error_guardar) }
            }
        }
    }

    /** La pantalla informa el estado de los permisos al entrar y al volver del sistema. */
    fun actualizarPermisos(notificaciones: Boolean, alarmasExactas: Boolean) {
        _uiState.update {
            it.copy(notificacionesPermitidas = notificaciones, alarmasExactasPermitidas = alarmasExactas)
        }
    }
}
