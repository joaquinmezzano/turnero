package com.turnero.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.turnero.app.data.local.entity.HorarioAtencionEntity
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.util.UUID

/**
 * DAO del horario de atención.
 *
 * **Toda `@Query` filtra `deletedAt IS NULL`**, igual que el resto de los DAO, aunque esta
 * tabla no tenga baja: el contrato es el mismo para todas las entidades.
 */
@Dao
interface HorarioAtencionDao {

    /**
     * Filas vivas. El orden es el del `TEXT` del enum: es estable, pero no es lunes a domingo.
     * El orden de la semana lo decide quien lo muestra.
     */
    @Query("SELECT * FROM horarios_atencion WHERE deletedAt IS NULL ORDER BY diaSemana")
    fun observarTodos(): Flow<List<HorarioAtencionEntity>>

    @Query("SELECT * FROM horarios_atencion WHERE deletedAt IS NULL AND diaSemana = :dia")
    suspend fun obtenerPorDia(dia: DayOfWeek): HorarioAtencionEntity?

    /** `@Insert` devuelve el rowid de SQLite, no el UUID. */
    @Insert
    suspend fun insertar(entity: HorarioAtencionEntity): Long

    /**
     * Edición en el lugar. `@Query` condicional y no `@Update`, como en `BloqueoDao`: el
     * `AND deletedAt IS NULL` hace que una fila borrada no se resucite.
     */
    @Query(
        "UPDATE horarios_atencion SET abierto = :abierto, horaInicio = :horaInicio, " +
            "horaFin = :horaFin, updatedAt = :updatedAt WHERE id = :id AND deletedAt IS NULL",
    )
    suspend fun actualizar(
        id: UUID,
        abierto: Boolean,
        horaInicio: LocalTime,
        horaFin: LocalTime,
        updatedAt: Instant,
    ): Int
}
