package com.turnero.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

/**
 * Fila de la tabla `bloqueos`.
 *
 * `id` es un `UUID` generado en Kotlin, igual que en el resto de las entidades, y Room lo
 * persiste nativo como BLOB de 16 bytes sin converter. `inicio` y `fin` usan el converter de
 * `Instant` que ya existe en `Converters.kt`.
 *
 * **Indice completo sobre `inicio`.** La consulta de agenda filtra por rango de `inicio`, y
 * el `@Index` de Room 2.8.5 no puede expresar `WHERE deletedAt IS NULL`; es la misma
 * limitacion documentada para `idx_turnos_vivos_inicio`.
 */
@Entity(
    tableName = "bloqueos",
    indices = [Index(value = ["inicio"], name = "idx_bloqueos_vivos_inicio")],
)
data class BloqueoEntity(
    @PrimaryKey val id: UUID,
    val inicio: Instant,
    val fin: Instant,
    val motivo: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant?,
)
