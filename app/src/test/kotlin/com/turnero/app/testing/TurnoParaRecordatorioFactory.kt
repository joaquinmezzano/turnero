package com.turnero.app.testing

import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.domain.recordatorio.TurnoParaRecordatorio
import java.time.Instant
import java.util.UUID

/** Constructor de [TurnoParaRecordatorio] con defaults validos. */
fun turnoParaRecordatorio(
    inicio: Instant,
    turnoId: UUID = UUID.randomUUID(),
    estado: EstadoTurno = EstadoTurno.PENDIENTE,
    clienteNombre: String = "Ana Pérez",
    servicioNombre: String = "Corte",
): TurnoParaRecordatorio = TurnoParaRecordatorio(
    turnoId = turnoId,
    inicio = inicio,
    estado = estado,
    clienteNombre = clienteNombre,
    servicioNombre = servicioNombre,
)
