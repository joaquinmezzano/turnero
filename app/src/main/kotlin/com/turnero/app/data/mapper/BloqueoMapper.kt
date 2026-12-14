package com.turnero.app.data.mapper

import com.turnero.app.data.local.entity.BloqueoEntity
import com.turnero.app.domain.model.Bloqueo

/** Entity <-> Domain. Hoy el mapeo es 1:1; si aparece una divergencia, se mueve aca. */
fun BloqueoEntity.toDomain(): Bloqueo = Bloqueo(
    id = id,
    inicio = inicio,
    fin = fin,
    motivo = motivo,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun Bloqueo.toEntity(): BloqueoEntity = BloqueoEntity(
    id = id,
    inicio = inicio,
    fin = fin,
    motivo = motivo,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)
