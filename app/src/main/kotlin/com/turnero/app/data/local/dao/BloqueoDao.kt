package com.turnero.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.turnero.app.data.local.entity.BloqueoEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.util.UUID

/**
 * DAO de bloqueos.
 *
 * **Toda `@Query` filtra `deletedAt IS NULL`**, igual que el resto de los DAO del proyecto.
 *
 * El rango es siempre semiabierto: `inicio < :hasta AND fin > :desde`. Es la traduccion a
 * SQL de `seSolapan` en `domain`, y por eso un bloqueo que termina 12:00 no aparece en el dia
 * que arranca 12:00.
 */
@Dao
interface BloqueoDao {

    /**
     * Bloqueos vivos que se cruzan con `[desde, hasta)`, ordenados por inicio.
     *
     * Incluye los que empezaron antes de `desde` y los que terminan despues de `hasta`: un
     * bloqueo multi-dia tiene que pintarse en todos los dias que cubre, recortado a la
     * ventana visible por la capa que arma la grilla.
     */
    @Query(
        "SELECT * FROM bloqueos " +
            "WHERE deletedAt IS NULL AND inicio < :hasta AND fin > :desde " +
            "ORDER BY inicio ASC",
    )
    fun observarDelDia(desde: Instant, hasta: Instant): Flow<List<BloqueoEntity>>

    /**
     * Bloqueos vivos que solapan con `[desde, hasta)`, con opcion de excluir uno.
     *
     * @param excluirId bloqueo a ignorar al editar, para que no choque consigo mismo.
     * `null` significa "no excluir ninguno".
     */
    @Query(
        "SELECT * FROM bloqueos " +
            "WHERE deletedAt IS NULL AND inicio < :hasta AND fin > :desde " +
            "AND (:excluirId IS NULL OR id != :excluirId) " +
            "ORDER BY inicio ASC",
    )
    suspend fun obtenerQueSolapan(
        desde: Instant,
        hasta: Instant,
        excluirId: UUID?,
    ): List<BloqueoEntity>

    @Query("SELECT * FROM bloqueos WHERE id = :id AND deletedAt IS NULL")
    suspend fun obtenerPorId(id: UUID): BloqueoEntity?

    /** `@Insert` devuelve el rowid de SQLite, no el UUID. El id lo conoce el modelo. */
    @Insert
    suspend fun insertar(entity: BloqueoEntity): Long

    /**
     * Edicion completa.
     *
     * Es un `@Query` condicional y no un `@Update` por el mismo motivo que en turnos:
     * `@Update` resolveria por PK y resucitaria un bloqueo liberado en la ventana intermedia.
     * El `AND deletedAt IS NULL` devuelve 0 y el repositorio lo traduce a
     * `ErrorBloqueo.NoExiste`.
     */
    @Query(
        "UPDATE bloqueos SET inicio = :inicio, fin = :fin, motivo = :motivo, " +
            "updatedAt = :updatedAt WHERE id = :id AND deletedAt IS NULL",
    )
    suspend fun actualizar(
        id: UUID,
        inicio: Instant,
        fin: Instant,
        motivo: String?,
        updatedAt: Instant,
    ): Int

    /**
     * Soft delete. El `AND deletedAt IS NULL` la hace idempotente: una segunda liberacion del
     * mismo id devuelve 0 y no pisa la fecha original.
     */
    @Query(
        "UPDATE bloqueos SET deletedAt = :momento, updatedAt = :momento " +
            "WHERE id = :id AND deletedAt IS NULL",
    )
    suspend fun marcarEliminado(id: UUID, momento: Instant): Int
}
