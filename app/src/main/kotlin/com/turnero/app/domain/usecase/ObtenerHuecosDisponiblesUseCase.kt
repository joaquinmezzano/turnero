package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.domain.model.huecosDisponibles
import com.turnero.app.domain.repository.BloqueoRepository
import com.turnero.app.domain.repository.HorarioAtencionRepository
import com.turnero.app.domain.repository.TurnoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/**
 * Huecos de un día: horas de inicio dentro del horario de atención de [LocalDate], que no
 * están ocupadas por un turno que bloquea ni por un bloqueo, y que no quedaron en el pasado.
 *
 * Día cerrado → lista vacía. La regla vive en [huecosDisponibles], la misma que usa la
 * agenda del día para sugerir la próxima hora libre.
 *
 * "Ahora" se lee del [ClockProvider] en cada emisión: no hay un reloj que avance solo (ver
 * la deuda del FAB en `config/TECH_DEBT.md`).
 */
class ObtenerHuecosDisponiblesUseCase @Inject constructor(
    private val turnos: TurnoRepository,
    private val bloqueos: BloqueoRepository,
    private val horarios: HorarioAtencionRepository,
    private val zonaHoraria: ZonaHorariaProvider,
    private val clock: ClockProvider,
) {
    operator fun invoke(fecha: LocalDate): Flow<List<LocalTime>> {
        val zona = zonaHoraria.zona()
        val desde = fecha.atStartOfDay(zona).toInstant()
        val hasta = fecha.plusDays(1).atStartOfDay(zona).toInstant()
        return combine(
            turnos.observarEnRango(desde, hasta),
            bloqueos.observarEnRango(desde, hasta),
            horarios.observarSemana(),
        ) { conServicio, bloqueosDelDia, semana ->
            huecosDisponibles(
                fecha = fecha,
                turnos = conServicio.map { it.turno },
                bloqueos = bloqueosDelDia,
                zona = zona,
                ventana = semana.ventana(fecha.dayOfWeek),
                ahora = clock.now(),
            )
        }
    }
}
