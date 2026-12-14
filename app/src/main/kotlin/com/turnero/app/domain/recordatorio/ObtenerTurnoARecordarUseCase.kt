package com.turnero.app.domain.recordatorio

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.domain.repository.TurnoRepository
import java.util.UUID
import javax.inject.Inject

/**
 * Relee el turno en el momento en que dispara su alarma y lo devuelve **solo si todavía
 * merece un aviso**: existe, no fue liberado, sigue en un estado a recordar ([ESTADOS_A_RECORDAR]) y no empezó.
 *
 * La alarma se programó con datos viejos; entre medio el turno pudo cancelarse, moverse o
 * cambiar de cliente. Leerlo de nuevo hace que la notificación muestre la versión actual o
 * no se muestre.
 */
class ObtenerTurnoARecordarUseCase @Inject constructor(
    private val turnos: TurnoRepository,
    private val clock: ClockProvider,
) {
    suspend operator fun invoke(turnoId: UUID): Result<TurnoParaRecordatorio?> =
        turnos.obtenerParaRecordatorio(turnoId).map { turno ->
            turno?.takeIf { seRecuerda(it.estado) && it.inicio > clock.now() }
        }
}
