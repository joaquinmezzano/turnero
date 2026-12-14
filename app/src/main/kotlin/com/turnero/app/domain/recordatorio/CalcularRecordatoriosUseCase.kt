package com.turnero.app.domain.recordatorio

import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** Ventana hacia adelante que se programa. AlarmManager limita las alarmas por app. */
val HORIZONTE_RECORDATORIOS: Duration = Duration.ofDays(30)

/**
 * Regla pura: qué recordatorios tienen que existir ahora.
 *
 * - `momento = inicio − anticipación`.
 * - Solo turnos en [ESTADOS_A_RECORDAR] (`PENDIENTE`, `CONFIRMADO`): un cancelado o
 *   atendido no se recuerda.
 * - Se descartan los momentos ya pasados (o exactamente ahora) y los turnos que arrancan
 *   después de `ahora + HORIZONTE_RECORDATORIOS`: el tick diario los incorpora a medida que
 *   la ventana avanza.
 * - [Anticipacion.SIN_RECORDATORIO] devuelve vacío, y la reconciliación cancela todo.
 */
class CalcularRecordatoriosUseCase @Inject constructor() {

    operator fun invoke(
        turnos: List<TurnoParaRecordatorio>,
        anticipacion: Anticipacion,
        ahora: Instant,
    ): List<Recordatorio> {
        val minutos = anticipacion.minutos ?: return emptyList()
        val limite = ahora.plus(HORIZONTE_RECORDATORIOS)
        return turnos
            .asSequence()
            .filter { seRecuerda(it.estado) }
            .filter { it.inicio < limite }
            .map { turno ->
                Recordatorio(
                    turnoId = turno.turnoId,
                    momento = turno.inicio.minus(Duration.ofMinutes(minutos)),
                    inicioTurno = turno.inicio,
                    clienteNombre = turno.clienteNombre,
                    servicioNombre = turno.servicioNombre,
                )
            }
            .filter { it.momento > ahora }
            .sortedBy { it.momento }
            .toList()
    }
}
