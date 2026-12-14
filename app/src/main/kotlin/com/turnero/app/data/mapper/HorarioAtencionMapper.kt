package com.turnero.app.data.mapper

import com.turnero.app.data.local.entity.HorarioAtencionEntity
import com.turnero.app.domain.model.HorarioAtencion

/** Entity <-> Domain. Hoy el mapeo es 1:1. */
fun HorarioAtencionEntity.toDomain(): HorarioAtencion = HorarioAtencion(
    id = id,
    diaSemana = diaSemana,
    abierto = abierto,
    horaInicio = horaInicio,
    horaFin = horaFin,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun HorarioAtencion.toEntity(): HorarioAtencionEntity = HorarioAtencionEntity(
    id = id,
    diaSemana = diaSemana,
    abierto = abierto,
    horaInicio = horaInicio,
    horaFin = horaFin,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)
