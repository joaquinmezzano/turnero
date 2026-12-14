package com.turnero.app.ui.screens.turnos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.turnero.app.domain.recordatorio.DebePedirPermisoNotificacionesUseCase
import com.turnero.app.domain.recordatorio.MarcarPermisoNotificacionesPedidoUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Decide si la agenda tiene que pedir `POST_NOTIFICATIONS` al entrar. Se pide **una sola
 * vez** en la vida de la instalación; después, el camino es Ajustes.
 *
 * Separado de `TurnosViewModel` a propósito: es una preocupación ajena a la grilla y así no
 * se agranda el constructor que ya comparten todos los tests de la agenda.
 */
@HiltViewModel
class PermisoNotificacionesViewModel @Inject constructor(
    private val debePedirPermiso: DebePedirPermisoNotificacionesUseCase,
    private val marcarPermisoPedido: MarcarPermisoNotificacionesPedidoUseCase,
) : ViewModel() {

    private val _debePedir = MutableStateFlow(false)
    val debePedir: StateFlow<Boolean> = _debePedir.asStateFlow()

    init {
        viewModelScope.launch {
            _debePedir.value = debePedirPermiso().getOrDefault(false)
        }
    }

    /** Se llama justo antes de lanzar el pedido: aunque el usuario lo ignore, no se repite. */
    fun marcarPedido() {
        _debePedir.value = false
        viewModelScope.launch { marcarPermisoPedido() }
    }
}
