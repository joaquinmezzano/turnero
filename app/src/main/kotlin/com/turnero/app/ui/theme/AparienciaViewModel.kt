package com.turnero.app.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.domain.apariencia.Apariencia
import com.turnero.app.domain.apariencia.GuardarColorDinamicoUseCase
import com.turnero.app.domain.apariencia.GuardarModoTemaUseCase
import com.turnero.app.domain.apariencia.ModoTema
import com.turnero.app.domain.apariencia.ObtenerAparienciaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Apariencia de la app. Lo usan `MainActivity`, para aplicar el tema, y Ajustes, para
 * cambiarlo; cada uno con su instancia, las dos leen la misma preferencia.
 *
 * [apariencia] arranca en `null` ("todavía no se leyó"): `MainActivity` no pinta hasta
 * tenerla, para no mostrar un frame claro a quien eligió el tema oscuro.
 */
@HiltViewModel
class AparienciaViewModel @Inject constructor(
    obtenerApariencia: ObtenerAparienciaUseCase,
    private val guardarModoTema: GuardarModoTemaUseCase,
    private val guardarColorDinamico: GuardarColorDinamicoUseCase,
) : ViewModel() {

    val apariencia: StateFlow<Apariencia?> = obtenerApariencia()
        // Sin preferencias legibles la app tiene que abrir igual, con el tema por defecto.
        .catch { emit(Apariencia()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _errorAlGuardar = MutableStateFlow(false)

    /** `true` si el último cambio no se pudo guardar; Ajustes lo muestra. */
    val errorAlGuardar: StateFlow<Boolean> = _errorAlGuardar.asStateFlow()

    fun cambiarModo(modo: ModoTema) {
        viewModelScope.launch {
            _errorAlGuardar.value = guardarModoTema(modo).isFailure
        }
    }

    fun cambiarColorDinamico(activado: Boolean) {
        viewModelScope.launch {
            _errorAlGuardar.value = guardarColorDinamico(activado).isFailure
        }
    }
}
