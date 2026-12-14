package com.turnero.app.ui.screens.ajustes

import androidx.annotation.StringRes
import com.turnero.app.domain.recordatorio.Anticipacion

/**
 * Estado de la pantalla de Ajustes.
 *
 * Los dos permisos los detecta la pantalla (son datos de Android) y los informa con
 * `AjustesViewModel.actualizarPermisos`; arrancan en `true` para no mostrar una advertencia
 * falsa durante el primer frame.
 *
 * Los campos de texto de la sección de mensajes tienen un **borrador** separado de lo
 * guardado: `null` = el usuario no tocó el campo y se muestra lo guardado. Así un cambio que
 * llega de DataStore no pisa lo que se está escribiendo.
 */
data class AjustesUiState(
    val anticipacion: Anticipacion? = null,
    val opciones: List<Anticipacion> = Anticipacion.entries,
    val notificacionesPermitidas: Boolean = true,
    val alarmasExactasPermitidas: Boolean = true,
    @StringRes val errorRes: Int? = null,
    /** Plantilla guardada; `null` = la de `strings.xml`, que resuelve la pantalla. */
    val plantillaGuardada: String? = null,
    val borradorPlantilla: String? = null,
    val prefijoPais: String = "",
    val borradorPrefijo: String? = null,
    @StringRes val errorContactoRes: Int? = null,
) {
    val cargando: Boolean get() = anticipacion == null && errorRes == null
    val plantillaModificada: Boolean get() = borradorPlantilla != null
    val usaPlantillaPropia: Boolean get() = plantillaGuardada != null
    val prefijoModificado: Boolean get() = borradorPrefijo != null && borradorPrefijo != prefijoPais
}
