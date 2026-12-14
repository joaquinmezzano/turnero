package com.turnero.app.data.repository

import androidx.room.withTransaction
import com.turnero.app.core.result.capturandoErrores
import com.turnero.app.data.local.TurneroDatabase
import com.turnero.app.data.local.dao.BloqueoDao
import com.turnero.app.data.local.dao.TurnoDao
import com.turnero.app.data.mapper.toDomain
import com.turnero.app.data.mapper.toEntity
import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.repository.BloqueoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/**
 * Implementacion Room de [BloqueoRepository].
 *
 * No contiene reglas de negocio: traduce entidad <-> modelo y envuelve las excepciones de
 * SQLite en `Result`. Las reglas (que estados bloquean, que es un rango valido) viven en
 * `domain` y llegan por parametro o ya aplicadas.
 *
 * **La base se inyecta entera** porque el chequeo de solapamiento y la escritura tienen que
 * ir en la misma transaccion. El chequeo es doble: primero contra turnos bloqueantes, despues
 * contra otros bloqueos. Ese orden es el que decide cual de los dos errores gana cuando hay
 * ambos, y el mensaje de turno ocupado es el mas informativo.
 */
class BloqueoRepositoryImpl @Inject constructor(
    private val dao: BloqueoDao,
    private val turnoDao: TurnoDao,
    private val db: TurneroDatabase,
) : BloqueoRepository {

    override fun observarEnRango(desde: Instant, hasta: Instant): Flow<List<Bloqueo>> =
        dao.observarDelDia(desde, hasta).map { filas -> filas.map { it.toDomain() } }

    override suspend fun obtenerPorId(id: UUID): Result<Bloqueo?> = capturandoErrores {
        dao.obtenerPorId(id)?.toDomain()
    }

    override suspend fun crear(bloqueo: Bloqueo): Result<UUID> = capturandoErrores {
        db.withTransaction {
            chequearHueco(bloqueo, excluirId = null)
            check(dao.insertar(bloqueo.toEntity()) != -1L) {
                "Room no pudo insertar el bloqueo ${bloqueo.id}"
            }
        }
        bloqueo.id
    }

    override suspend fun actualizar(bloqueo: Bloqueo): Result<Unit> = capturandoErrores {
        db.withTransaction {
            chequearHueco(bloqueo, excluirId = bloqueo.id)
            if (dao.actualizar(
                    id = bloqueo.id,
                    inicio = bloqueo.inicio,
                    fin = bloqueo.fin,
                    motivo = bloqueo.motivo,
                    updatedAt = bloqueo.updatedAt,
                ) == 0
            ) {
                throw ErrorBloqueo.NoExiste
            }
        }
    }

    override suspend fun eliminar(id: UUID, momento: Instant): Result<Unit> = capturandoErrores {
        if (dao.marcarEliminado(id, momento) == 0) throw ErrorBloqueo.NoExiste
    }

    /**
     * Falla si el rango del bloqueo no esta libre.
     *
     * **Solo se llama dentro de `withTransaction`.** Suelta, el chequeo y la escritura serian
     * dos pasos y un doble toque podria dejar un turno y un bloqueo en la misma hora.
     *
     * El chequeo contra turnos no excluye ningun id: un bloqueo nunca comparte id con un
     * turno. El chequeo contra bloqueos excluye al propio al editar.
     */
    private suspend fun chequearHueco(bloqueo: Bloqueo, excluirId: UUID?) {
        val turnos = turnoDao.obtenerQueSolapan(
            desde = bloqueo.inicio,
            hasta = bloqueo.fin,
            excluirId = null,
            estados = NOMBRES_DE_LOS_ESTADOS_QUE_BLOQUEAN,
        )
        if (turnos.isNotEmpty()) throw ErrorBloqueo.SolapaConTurno

        val bloqueos = dao.obtenerQueSolapan(
            desde = bloqueo.inicio,
            hasta = bloqueo.fin,
            excluirId = excluirId,
        )
        if (bloqueos.isNotEmpty()) throw ErrorBloqueo.SolapaConBloqueo
    }
}
