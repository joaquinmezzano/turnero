package com.turnero.app.ui.screens.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.R
import com.turnero.app.domain.contacto.ErrorContacto
import com.turnero.app.domain.contacto.GuardarPlantillaMensajeUseCase
import com.turnero.app.domain.contacto.GuardarPrefijoPaisUseCase
import com.turnero.app.domain.contacto.ObtenerPreferenciasContactoUseCase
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
    private val obtenerPreferenciasContacto: ObtenerPreferenciasContactoUseCase,
    private val guardarPlantillaMensaje: GuardarPlantillaMensajeUseCase,
    private val guardarPrefijoPais: GuardarPrefijoPaisUseCase,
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
        viewModelScope.launch {
            obtenerPreferenciasContacto()
                .catch { _uiState.update { it.copy(errorContactoRes = R.string.ajustes_error_carga) } }
                .collect { contacto ->
                    _uiState.update {
                        it.copy(plantillaGuardada = contacto.plantilla, prefijoPais = contacto.prefijoPais)
                    }
                }
        }
    }

    fun editarPlantilla(texto: String) {
        _uiState.update { it.copy(borradorPlantilla = texto, errorContactoRes = null) }
    }

    /** Guarda el borrador. Si no se tocó el campo no hay nada que guardar. */
    fun guardarPlantilla() {
        val borrador = _uiState.value.borradorPlantilla ?: return
        persistirPlantilla(borrador)
    }

    /** Vuelve a la plantilla por defecto y descarta el borrador. */
    fun restaurarPlantilla() {
        persistirPlantilla(null)
    }

    private fun persistirPlantilla(plantilla: String?) {
        viewModelScope.launch {
            guardarPlantillaMensaje(plantilla)
                .onSuccess {
                    // Se refleja ya lo guardado para que el campo no parpadee con el valor
                    // anterior hasta que DataStore re-emita.
                    _uiState.update {
                        it.copy(
                            plantillaGuardada = plantilla?.trim()?.takeIf(String::isNotEmpty),
                            borradorPlantilla = null,
                            errorContactoRes = null,
                        )
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(errorContactoRes = error.aErrorContactoRes()) } }
        }
    }

    fun editarPrefijo(texto: String) {
        _uiState.update { it.copy(borradorPrefijo = texto, errorContactoRes = null) }
    }

    fun guardarPrefijo() {
        val borrador = _uiState.value.borradorPrefijo ?: return
        viewModelScope.launch {
            guardarPrefijoPais(borrador)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            prefijoPais = borrador.filter(Char::isDigit),
                            borradorPrefijo = null,
                            errorContactoRes = null,
                        )
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(errorContactoRes = error.aErrorContactoRes()) } }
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

private fun Throwable.aErrorContactoRes(): Int = when (this) {
    is ErrorContacto.PlantillaDemasiadoLarga -> R.string.ajustes_error_plantilla_larga
    is ErrorContacto.PrefijoInvalido -> R.string.ajustes_error_prefijo
    else -> R.string.ajustes_error_guardar_contacto
}
