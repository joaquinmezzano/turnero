package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.domain.model.OcupacionDia
import com.turnero.app.domain.model.calcularOcupacion
import com.turnero.app.domain.repository.BloqueoRepository
import com.turnero.app.domain.repository.HorarioAtencionRepository
import com.turnero.app.domain.repository.TurnoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import javax.inject.Inject

/**
 * Ocupación de cada día de un período, para los resúmenes de semana y mes.
 *
 * `[desde, hasta]` es **inclusivo** en fechas locales y se convierte al rango semiabierto
 * `[desde 00:00, hasta + 1 día 00:00)` con la zona inyectada. Hace una sola consulta por
 * tabla sobre todo el período y reparte en `domain` ([calcularOcupacion]): sin SQL nuevo, y
 * con la misma regla que la grilla del día.
 *
 * Devuelve una entrada por fecha, también para los días vacíos.
 *
 * Cada día se mide contra la ventana de **su** día de la semana según el horario de atención
 * (Slice 6): `horasDisponibles` cambia de un día a otro y es 0 en un día cerrado. Un cambio de
 * horario re-emite el período.
 */
class ObtenerOcupacionUseCase @Inject constructor(
    private val turnos: TurnoRepository,
    private val bloqueos: BloqueoRepository,
    private val horarios: HorarioAtencionRepository,
    private val zonaHoraria: ZonaHorariaProvider,
) {
    operator fun invoke(desde: LocalDate, hasta: LocalDate): Flow<List<OcupacionDia>> {
        val zona = zonaHoraria.zona()
        val inicio = desde.atStartOfDay(zona).toInstant()
        val fin = hasta.plusDays(1).atStartOfDay(zona).toInstant()
        val fechas = generateSequence(desde) { it.plusDays(1) }
            .takeWhile { !it.isAfter(hasta) }
            .toList()
        return combine(
            turnos.observarEnRango(inicio, fin),
            bloqueos.observarEnRango(inicio, fin),
            horarios.observarSemana(),
        ) { conServicio, bloqueosDelRango, semana ->
            calcularOcupacion(
                fechas = fechas,
                turnos = conServicio.map { it.turno },
                bloqueos = bloqueosDelRango,
                zona = zona,
                horario = semana,
            )
        }
    }
}
