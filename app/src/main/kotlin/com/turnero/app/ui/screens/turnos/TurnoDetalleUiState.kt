package com.turnero.app.ui.screens.turnos

import com.turnero.app.domain.contacto.DestinosContacto
import com.turnero.app.domain.model.AccionTurno
import com.turnero.app.domain.model.Turno

data class TurnoDetalleUiState(
    val turno: Turno? = null,
    val clienteNombre: String = "",
    val servicioNombre: String = "",
    val acciones: Set<AccionTurno> = emptySet(),
    val cargando: Boolean = true,
    val errorRes: Int? = null,
    /** Destinos de contacto del cliente del turno, ya normalizados con el prefijo de Ajustes. */
    val destinos: DestinosContacto = DestinosContacto.NINGUNO,
    /** Plantilla del mensaje; `null` = la de `strings.xml`. */
    val plantilla: String? = null,
)
