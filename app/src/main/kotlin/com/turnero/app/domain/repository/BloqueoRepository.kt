package com.turnero.app.domain.repository

import com.turnero.app.domain.model.Bloqueo
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.util.UUID

/**
 * Contrato de persistencia de bloqueos. Lo declara `domain`, lo implementa `data`.
 *
 * Todas las lecturas excluyen `deletedAt` informado: el borrado es logico y la UI nunca debe
 * ver franjas liberadas.
 *
 * **No expone el chequeo de solapamiento como metodo separado.** El chequeo y la escritura
 * tienen que ser atomicos: si la UI pudiera consultar "esta libre" y despues escribir, dos
 * toques rapidos guardarian un turno y un bloqueo en la misma hora. El chequeo vive dentro de
 * [crear] y [actualizar], en la misma transaccion de Room.
 */
interface BloqueoRepository {

    /**
     * Bloqueos vivos que se cruzan con `[desde, hasta)`, ordenados por inicio.
     *
     * La interseccion es `inicio < hasta && fin > desde`, la misma regla semiabierta de
     * `seSolapan`. Devuelve los que arrancaron antes de `desde` o terminan despues de `hasta`
     * porque un bloqueo multi-dia tiene que verse en todos los dias que cubre.
     */
    fun observarEnRango(desde: Instant, hasta: Instant): Flow<List<Bloqueo>>

    /** Bloqueo no liberado con ese id, o `null` si no existe / ya fue liberado. */
    suspend fun obtenerPorId(id: UUID): Result<Bloqueo?>

    /**
     * Inserta el bloqueo **si el rango no se solapa** con un turno bloqueante ni con otro
     * bloqueo vivo.
     */
    suspend fun crear(bloqueo: Bloqueo): Result<UUID>

    /**
     * Reemplaza el bloqueo existente aplicando el mismo chequeo que [crear] pero
     * **excluyendo al propio bloqueo**: si no, se solaparia consigo mismo.
     */
    suspend fun actualizar(bloqueo: Bloqueo): Result<Unit>

    /** Soft delete: marca `deletedAt`, no borra la fila. */
    suspend fun eliminar(id: UUID, momento: Instant): Result<Unit>
}
