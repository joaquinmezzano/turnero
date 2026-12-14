package com.turnero.app.domain.recordatorio

import com.turnero.app.domain.model.EstadoTurno
import java.time.Instant
import java.util.UUID

/**
 * Lo mínimo de un turno para armar su recordatorio: cuándo, en qué estado y el texto.
 *
 * Los nombres de cliente y servicio salen de un `JOIN` que **no** filtra el `deletedAt` del
 * cliente ni del servicio: el turno sigue agendado aunque el catálogo haya cambiado (mismo
 * criterio que `TurnoConServicio`).
 */
data class TurnoParaRecordatorio(
    val turnoId: UUID,
    val inicio: Instant,
    val estado: EstadoTurno,
    val clienteNombre: String,
    val servicioNombre: String,
)
