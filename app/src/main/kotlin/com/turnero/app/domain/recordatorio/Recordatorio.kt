package com.turnero.app.domain.recordatorio

import java.time.Instant
import java.util.UUID

/**
 * Aviso que el profesional tiene que recibir antes de un turno.
 *
 * Es lo que se reconcilia contra el `AlarmManager`: la identidad de la alarma es
 * [turnoId] (un turno tiene a lo sumo un recordatorio), y [momento] es cuándo dispara.
 * Los datos del texto viajan para que el programador no tenga que volver a leer la base,
 * aunque el receptor los relee igual al disparar (ver `RecordatorioReceiver`).
 */
data class Recordatorio(
    val turnoId: UUID,
    val momento: Instant,
    val inicioTurno: Instant,
    val clienteNombre: String,
    val servicioNombre: String,
)
