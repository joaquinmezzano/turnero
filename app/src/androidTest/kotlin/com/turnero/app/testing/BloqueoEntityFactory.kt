package com.turnero.app.testing

import com.turnero.app.data.local.entity.BloqueoEntity
import com.turnero.app.domain.model.Bloqueo
import java.time.Instant
import java.util.UUID

/**
 * Constructor de `BloqueoEntity` con defaults validos.
 *
 * Va duplicado del de `src/test` a proposito: `androidTest` no ve el source set `test`.
 * `INICIO_BASE` y `INSTANTE_BASE` son los mismos del resto de las factories.
 */
fun entidadBloqueo(
    id: UUID = UUID.randomUUID(),
    inicio: Instant = INICIO_BASE,
    fin: Instant = INICIO_BASE.plusSeconds(3_600),
    motivo: String? = null,
    createdAt: Instant = INSTANTE_BASE,
    updatedAt: Instant = createdAt,
    deletedAt: Instant? = null,
): BloqueoEntity = BloqueoEntity(
    id = id,
    inicio = inicio,
    fin = fin,
    motivo = motivo,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

/**
 * Contraparte de dominio de [entidadBloqueo], la que recibe `BloqueoRepositoryImpl.crear`.
 *
 * Misma forma y defaults que el `bloqueo(...)` de `src/test/BloqueoFactory.kt`, para que un
 * test pueda moverse de un source set al otro sin reescribir las llamadas.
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
