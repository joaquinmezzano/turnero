package com.turnero.app.testing

import com.turnero.app.data.local.entity.HorarioAtencionEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.util.UUID

/** Fila de `horarios_atencion` con defaults razonables: lunes abierto de 09:00 a 18:00. */
fun entidadHorario(
    dia: DayOfWeek = DayOfWeek.MONDAY,
    abierto: Boolean = true,
    horaInicio: LocalTime = LocalTime.of(9, 0),
    horaFin: LocalTime = LocalTime.of(18, 0),
    deletedAt: Instant? = null,
    id: UUID = UUID.randomUUID(),
): HorarioAtencionEntity = HorarioAtencionEntity(
    id = id,
    diaSemana = dia,
    abierto = abierto,
    horaInicio = horaInicio,
    horaFin = horaFin,
    createdAt = INSTANTE_BASE,
    updatedAt = INSTANTE_BASE,
    deletedAt = deletedAt,
)
