package com.turnero.app.domain.busqueda

import com.turnero.app.domain.model.EstadoTurno
import java.util.UUID

/**
 * Criterios de la búsqueda de turnos. Todos se combinan con AND.
 *
 * @property texto parte del nombre del cliente; sin acentos ni mayúsculas que importen.
 * @property servicioId `null` = cualquier servicio.
 * @property estados vacío = cualquier estado. Un conjunto vacío nunca significa "ninguno":
 *   una búsqueda que por construcción no devuelve nada no le sirve a nadie.
 */
data class FiltroTurnos(
    val texto: String = "",
    val periodo: PeriodoBusqueda = PeriodoBusqueda.Proximos,
    val servicioId: UUID? = null,
    val estados: Set<EstadoTurno> = emptySet(),
) {
    /** `true` si algún criterio, además del período, achica el resultado. */
    val tieneCriterios: Boolean
        get() = texto.isNotBlank() || servicioId != null || estados.isNotEmpty()
}
