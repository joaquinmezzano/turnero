package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.repository.BloqueoRepository
import java.util.UUID
import javax.inject.Inject

/**
 * Baja logica de un bloqueo: marca `deletedAt`, nunca borra la fila (ver AGENTS.md).
 *
 * Consulta antes de borrar para distinguir "no existe" de "ya fue liberado": el DAO filtra
 * `deletedAt IS NULL`, asi que una segunda baja no tocaria ninguna fila.
 */
class EliminarBloqueoUseCase @Inject constructor(
    private val bloqueos: BloqueoRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(id: UUID): Result<Unit> {
        val existente = bloqueos.obtenerPorId(id).getOrElse { return Result.failure(it) }
            ?: return Result.failure(ErrorBloqueo.NoExiste)

        return bloqueos.eliminar(existente.id, clock.now())
    }
}
