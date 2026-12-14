package com.turnero.app.ui.screens.ajustes

import androidx.annotation.StringRes
import com.turnero.app.domain.recordatorio.Anticipacion

/**
 * Estado de la pantalla de Ajustes.
 *
 * Los dos permisos los detecta la pantalla (son datos de Android) y los informa con
 * `AjustesViewModel.actualizarPermisos`; arrancan en `true` para no mostrar una advertencia
 * falsa durante el primer frame.
 */
data class AjustesUiState(
    val anticipacion: Anticipacion? = null,
    val opciones: List<Anticipacion> = Anticipacion.entries,
    val notificacionesPermitidas: Boolean = true,
    val alarmasExactasPermitidas: Boolean = true,
    @StringRes val errorRes: Int? = null,
) {
    val cargando: Boolean get() = anticipacion == null && errorRes == null
}
