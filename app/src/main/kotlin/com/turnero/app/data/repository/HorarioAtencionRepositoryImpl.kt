package com.turnero.app.data.repository

import androidx.room.withTransaction
import com.turnero.app.core.result.capturandoErrores
import com.turnero.app.data.local.TurneroDatabase
import com.turnero.app.data.local.dao.HorarioAtencionDao
import com.turnero.app.data.mapper.toDomain
import com.turnero.app.data.mapper.toEntity
import com.turnero.app.domain.model.HorarioAtencion
import com.turnero.app.domain.model.HorarioSemanal
import com.turnero.app.domain.model.VENTANA_POR_DEFECTO
import com.turnero.app.domain.model.VentanaAtencion
import com.turnero.app.domain.model.ventana
import com.turnero.app.domain.repository.HorarioAtencionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import javax.inject.Inject

/**
 * Implementación Room de [HorarioAtencionRepository].
 *
 * La regla "día sin fila → ventana por defecto, cerrado → `null`" vive en `domain`
 * ([HorarioSemanal], [ventana]); acá solo se traduce y se envuelve en `Result`.
 *
 * **El upsert va en una transacción**: buscar la fila del día y escribir son dos pasos, y sin
 * transacción dos guardados seguidos del mismo día podrían insertar dos veces y chocar contra
 * el índice único.
 */
class HorarioAtencionRepositoryImpl @Inject constructor(
    private val dao: HorarioAtencionDao,
    private val db: TurneroDatabase,
) : HorarioAtencionRepository {

    override fun observarSemana(): Flow<HorarioSemanal> =
        dao.observarTodos().map { filas -> HorarioSemanal.desde(filas.map { it.toDomain() }) }

    override suspend fun obtenerVentana(dia: DayOfWeek): Result<VentanaAtencion?> = capturandoErrores {
        val fila = dao.obtenerPorDia(dia) ?: return@capturandoErrores VENTANA_POR_DEFECTO
        fila.toDomain().ventana()
    }

    override suspend fun guardar(horario: HorarioAtencion): Result<Unit> = capturandoErrores {
        db.withTransaction {
            val existente = dao.obtenerPorDia(horario.diaSemana)
            if (existente == null) {
                check(dao.insertar(horario.toEntity()) != -1L) {
                    "Room no pudo insertar el horario de ${horario.diaSemana}"
                }
            } else {
                check(
                    dao.actualizar(
                        id = existente.id,
                        abierto = horario.abierto,
                        horaInicio = horario.horaInicio,
                        horaFin = horario.horaFin,
                        updatedAt = horario.updatedAt,
                    ) == 1,
                ) { "Room no pudo actualizar el horario de ${horario.diaSemana}" }
            }
        }
    }
}
