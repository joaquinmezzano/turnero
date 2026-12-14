package com.turnero.app.domain.model

import java.time.Instant
import java.util.UUID

/**
 * Franja horaria en la que el profesional no atiende.
 *
 * `inicio` y `fin` son `Instant` anclados a la hora en punto, igual que un turno: la hora es
 * la unidad de reserva del producto y la grilla fusiona celdas enteras. El intervalo es
 * **semiabierto** `[inicio, fin)`, asi que un bloqueo que termina 12:00 no choca con un turno
 * que arranca 12:00 (ver [seSolapan]).
 *
 * Un bloqueo de un dia completo es `08:00 -> 23:00` en hora local: el fin es exclusivo y las
 * 23:00 cubren la ultima fila de la grilla (22:00). Sin ese cierre, el ultimo horario quedaria
 * agendable dentro de un bloqueo "de todo el dia".
 *
 * `motivo` es texto libre opcional (vacaciones, feriado, ausencia). Un bloqueo sin motivo se
 * muestra como "Bloqueado". Soft delete obligatorio, igual que el resto de las entidades.
 */
data class Bloqueo(
    val id: UUID,
    val inicio: Instant,
    val fin: Instant,
    val motivo: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant?,
)
