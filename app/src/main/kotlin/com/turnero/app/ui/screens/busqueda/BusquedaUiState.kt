package com.turnero.app.ui.screens.busqueda

import androidx.annotation.StringRes
import com.turnero.app.domain.busqueda.FiltroTurnos
import com.turnero.app.domain.busqueda.PeriodoBusqueda
import com.turnero.app.domain.busqueda.TurnoEncontrado
import com.turnero.app.domain.model.Servicio

/**
 * Estado de la búsqueda de turnos.
 *
 * El [filtro] se actualiza **sincrónicamente** con cada cambio del usuario (el campo de texto
 * lo lee de acá y un valor que llega tarde mueve el cursor); los [resultados] llegan después,
 * cuando Room responde.
 */
data class BusquedaUiState(
    val filtro: FiltroTurnos = FiltroTurnos(),
    val resultados: List<TurnoEncontrado> = emptyList(),
    /** Catálogo vivo, para el selector de servicio. */
    val servicios: List<Servicio> = emptyList(),
    val cargando: Boolean = true,
    @StringRes val errorRes: Int? = null,
) {
    /** Hay algo distinto de la búsqueda inicial que "Limpiar" pueda deshacer. */
    val filtrosActivos: Boolean
        get() = filtro.tieneCriterios || filtro.periodo != PeriodoBusqueda.Proximos

    val nombreServicioElegido: String?
        get() = filtro.servicioId?.let { id -> servicios.firstOrNull { it.id == id }?.nombre }
}
