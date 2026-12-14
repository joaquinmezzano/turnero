package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.repository.BloqueoRepository
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject

/**
 * Edicion de un bloqueo: rango y motivo.
 *
 * Rescata el bloqueo existente para preservar `id` y `createdAt`, y para responder
 * `NoExiste` si ya fue liberado. La validacion de rango es la misma del alta y el
 * solapamiento se chequea en el repositorio excluyendo al propio bloqueo.
 */
class ActualizarBloqueoUseCase @Inject constructor(
    private val bloqueos: BloqueoRepository,
    private val clock: ClockProvider,
    private val zonaHoraria: ZonaHorariaProvider,
) {
    suspend operator fun invoke(
        id: UUID,
        inicioFecha: LocalDate,
        inicioHora: LocalTime,
        finFecha: LocalDate,
        finHora: LocalTime,
        motivo: String?,
    ): Result<Unit> {
        val existente = bloqueos.obtenerPorId(id).getOrElse { return Result.failure(it) }
            ?: return Result.failure(ErrorBloqueo.NoExiste)

        val rango = anclarRangoBloqueo(
            inicioFecha = inicioFecha,
            inicioHora = inicioHora,
            finFecha = finFecha,
            finHora = finHora,
            zona = zonaHoraria.zona(),
        ) ?: return Result.failure(ErrorBloqueo.FinAntesDeInicio)

        return bloqueos.actualizar(
            existente.copy(
                inicio = rango.inicio,
                fin = rango.fin,
                motivo = normalizarTextoOpcional(motivo),
                updatedAt = clock.now(),
            ),
        )
    }
}
