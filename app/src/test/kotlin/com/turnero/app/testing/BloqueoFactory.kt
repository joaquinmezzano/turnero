package com.turnero.app.testing

import com.turnero.app.domain.model.Bloqueo
import java.time.Instant
import java.util.UUID

/**
 * Constructor de `Bloqueo` con defaults válidos para un bloqueo guardado.
 *
 * `inicio` cae en `INICIO_BASE` (10:00 hora Argentina de la fecha base) y `fin` una hora más
 * tarde, así el rango del default es un bloqueo limpio de 10:00 a 11:00.
 */
fun bloqueo(
    id: UUID = UUID.randomUUID(),
    inicio: Instant = INICIO_BASE,
    fin: Instant = INICIO_BASE.plusSeconds(3_600),
    motivo: String? = null,
    createdAt: Instant = INSTANTE_BASE,
    updatedAt: Instant = createdAt,
    deletedAt: Instant? = null,
): Bloqueo = Bloqueo(
    id = id,
    inicio = inicio,
    fin = fin,
    motivo = motivo,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)
