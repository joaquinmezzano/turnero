package com.turnero.app.domain.recordatorio

import com.turnero.app.domain.model.EstadoTurno

/**
 * Estados de un turno que todavía merecen recordatorio: los que siguen agendados.
 *
 * **No es `ESTADOS_QUE_BLOQUEAN`.** `ATENDIDO` bloquea el horario (el turno ocurrió), pero
 * un turno ya atendido no se recuerda. Que el conjunto sea distinto es deliberado.
 */
val ESTADOS_A_RECORDAR: Set<EstadoTurno> = setOf(EstadoTurno.PENDIENTE, EstadoTurno.CONFIRMADO)

/** `true` si un turno en este estado tiene que recibir recordatorio. */
fun seRecuerda(estado: EstadoTurno): Boolean = estado in ESTADOS_A_RECORDAR
