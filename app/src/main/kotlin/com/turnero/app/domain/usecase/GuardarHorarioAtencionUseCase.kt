package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.domain.model.ErrorHorario
import com.turnero.app.domain.model.HORA_MAXIMA_HORARIO
import com.turnero.app.domain.model.HORA_MINIMA_HORARIO
import com.turnero.app.domain.model.HorarioAtencion
import com.turnero.app.domain.repository.HorarioAtencionRepository
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject

/**
 * Guarda el horario de un día de la semana (upsert por día).
 *
 * Las horas se validan **también con el día cerrado**: se conservan para cuando se reabra, y
 * un horario inválido guardado "dormido" aparecería como error recién al abrir el día.
 *
 * El `id` y el `createdAt` que arma acá solo se usan si el día no tenía fila: el repositorio
 * conserva los de la fila existente.
 */
class GuardarHorarioAtencionUseCase @Inject constructor(
    private val horarios: HorarioAtencionRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(
        dia: DayOfWeek,
        abierto: Boolean,
        horaInicio: LocalTime,
        horaFin: LocalTime,
    ): Result<Unit> {
        validarHorario(horaInicio, horaFin)?.let { return Result.failure(it) }
        val ahora = clock.now()
        return horarios.guardar(
            HorarioAtencion(
                id = UUID.randomUUID(),
                diaSemana = dia,
                abierto = abierto,
                horaInicio = horaInicio,
                horaFin = horaFin,
                createdAt = ahora,
                updatedAt = ahora,
                deletedAt = null,
            ),
        )
    }
}

/**
 * Reglas del horario: horas en punto, inicio entre 06:00 y 22:00, fin entre inicio + 1 h y
 * 23:00 (exclusivo). Devuelve el primer error o `null`.
 */
internal fun validarHorario(horaInicio: LocalTime, horaFin: LocalTime): ErrorHorario? = when {
    !horaInicio.esEnPunto() || !horaFin.esEnPunto() -> ErrorHorario.FueraDeRango
    !horaFin.isAfter(horaInicio) -> ErrorHorario.FinAntesDeInicio
    horaInicio.isBefore(HORA_MINIMA_HORARIO) || horaFin.isAfter(HORA_MAXIMA_HORARIO) -> ErrorHorario.FueraDeRango
    else -> null
}

private fun LocalTime.esEnPunto(): Boolean = minute == 0 && second == 0 && nano == 0
