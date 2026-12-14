package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.repository.BloqueoRepository
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject

/**
 * Alta de un bloqueo.
 *
 * **Los `Instant` los construye este use case**, no la pantalla: la UI manda fecha y hora
 * locales y el dominio las ancla con la zona inyectada. Asi la UI no puede guardar un bloqueo
 * en 10:37 ni decidir la zona horaria por su cuenta.
 *
 * No se prohiben bloqueos en el pasado: registrar un feriado o una ausencia pasada es un
 * hecho valido y no rompe ninguna regla de agenda. El solapamiento lo chequea el repositorio
 * dentro de la misma transaccion que la insercion.
 */
class CrearBloqueoUseCase @Inject constructor(
    private val bloqueos: BloqueoRepository,
    private val clock: ClockProvider,
    private val zonaHoraria: ZonaHorariaProvider,
) {
    suspend operator fun invoke(
        inicioFecha: LocalDate,
        inicioHora: LocalTime,
        finFecha: LocalDate,
        finHora: LocalTime,
        motivo: String?,
    ): Result<UUID> {
        val rango = anclarRangoBloqueo(
            inicioFecha = inicioFecha,
            inicioHora = inicioHora,
            finFecha = finFecha,
            finHora = finHora,
            zona = zonaHoraria.zona(),
        ) ?: return Result.failure(ErrorBloqueo.FinAntesDeInicio)

        val ahora = clock.now()
        return bloqueos.crear(
            Bloqueo(
                id = UUID.randomUUID(),
                inicio = rango.inicio,
                fin = rango.fin,
                motivo = normalizarTextoOpcional(motivo),
                createdAt = ahora,
                updatedAt = ahora,
                deletedAt = null,
            ),
        )
    }
}
