package com.turnero.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.util.UUID

/**
 * Fila de la tabla `horarios_atencion`: el horario de un día de la semana.
 *
 * - `diaSemana` es un enum y Room lo persiste nativo como `TEXT` (`MONDAY`...).
 * - `horaInicio`/`horaFin` usan el converter `LocalTime ↔ Int` (minutos desde 00:00) de
 *   `Converters.kt`. `horaFin` es exclusiva.
 * - `id` es `UUID` nativo (BLOB), sin converter, como el resto de las entidades.
 *
 * **Índice único sobre `diaSemana`.** Garantiza una fila por día: la escritura es un upsert
 * dentro de una transacción. Como la tabla nunca se borra (soft delete por contrato, pero sin
 * baja), el índice no choca con filas con `deletedAt`.
 */
@Entity(
    tableName = "horarios_atencion",
    indices = [Index(value = ["diaSemana"], name = "idx_horarios_atencion_dia", unique = true)],
)
data class HorarioAtencionEntity(
    @PrimaryKey val id: UUID,
    val diaSemana: DayOfWeek,
    val abierto: Boolean,
    val horaInicio: LocalTime,
    val horaFin: LocalTime,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant?,
)
