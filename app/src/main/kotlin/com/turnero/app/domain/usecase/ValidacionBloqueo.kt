package com.turnero.app.domain.usecase

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Rango de bloqueo ya validado y anclado a la hora.
 *
 * Los dos extremos son `Instant` construidos con la zona inyectada, no con la del sistema.
 */
internal data class RangoBloqueo(
    val inicio: Instant,
    val fin: Instant,
)

/**
 * Ancla fecha + hora de inicio y fin, y exige `fin > inicio`.
 *
 * Vive aparte de `ValidacionTurno.kt` porque la regla es distinta: un turno solo ancla su
 * inicio, un bloqueo tiene dos extremos que se comparan entre si. Comparte [anclarInicio]
 * para que la hora en punto y la zona se resuelvan en un solo lugar.
 *
 * Devuelve `null` cuando el fin no es posterior al inicio; el use case lo traduce a
 * `ErrorBloqueo.FinAntesDeInicio`.
 */
internal fun anclarRangoBloqueo(
    inicioFecha: LocalDate,
    inicioHora: LocalTime,
    finFecha: LocalDate,
    finHora: LocalTime,
    zona: ZoneId,
): RangoBloqueo? {
    val inicio = anclarInicio(inicioFecha, inicioHora, zona)
    val fin = anclarInicio(finFecha, finHora, zona)
    return if (fin.isAfter(inicio)) RangoBloqueo(inicio, fin) else null
}
