package com.turnero.app.domain.recordatorio

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.result.capturandoErrores
import com.turnero.app.domain.repository.TurnoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

/**
 * Lee los turnos futuros y la anticipación, calcula los recordatorios deseados y le pide al
 * [ProgramadorRecordatorios] que reconcilie.
 *
 * Tiene dos formas:
 * - [invoke]: una sola pasada. La usan los broadcasts (boot, hora, zona, tick diario).
 * - [continuo]: reconcilia en cada cambio de la tabla de turnos o de la anticipación. Lo
 *   colecciona `CoordinadorRecordatorios` mientras vive el proceso, así que ningún use case
 *   de escritura necesita acordarse de reprogramar.
 *
 * La consulta trae `[ahora, ahora + 2 × horizonte)` y el recorte fino al horizonte lo hace
 * [CalcularRecordatoriosUseCase] con el `ahora` de **cada** emisión: un proceso que vive
 * varios días no deja afuera turnos que entraron a la ventana después de suscribirse.
 */
class SincronizarRecordatoriosUseCase @Inject constructor(
    private val turnos: TurnoRepository,
    private val preferencias: PreferenciasRecordatorio,
    private val programador: ProgramadorRecordatorios,
    private val calcular: CalcularRecordatoriosUseCase,
    private val clock: ClockProvider,
) {

    suspend operator fun invoke(): Result<Unit> = capturandoErrores {
        programador.reconciliar(deseados().first())
    }

    fun continuo(): Flow<List<Recordatorio>> = deseados().onEach { programador.reconciliar(it) }

    private fun deseados(): Flow<List<Recordatorio>> {
        val ahora = clock.now()
        val hasta = ahora.plus(HORIZONTE_RECORDATORIOS.multipliedBy(2))
        return combine(
            turnos.observarParaRecordatorios(ahora, hasta),
            preferencias.anticipacion,
        ) { futuros, anticipacion ->
            calcular(futuros, anticipacion, clock.now())
        }
    }
}
