package com.turnero.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Cuánto está ocupado un día de la agenda, para los resúmenes de semana y mes.
 *
 * No es una agenda: responde "¿qué tan ocupado estoy?". La métrica son las filas (horas) de
 * la ventana tapadas por un turno que bloquea o por un bloqueo, con la **misma regla** que
 * usa la grilla del día (ver [filasOcupadas]). Así el resumen y la grilla nunca se
 * contradicen.
 */
data class OcupacionDia(
    val fecha: LocalDate,
    /** Turnos que bloquean (`bloqueaHorario`) y arrancan ese día local. */
    val turnos: Int,
    /** Filas de la ventana tapadas por un turno que bloquea o por un bloqueo. 0..15. */
    val horasOcupadas: Int,
    val tieneBloqueo: Boolean,
)

/**
 * Cantidad de filas (horas) de la ventana: `[desde, hasta + 1h)`.
 *
 * `hasta` es la última hora de **inicio** admitida, así que su fila también cuenta: con
 * [VENTANA_POR_DEFECTO] son las 15 filas de 08:00 a 22:00.
 */
fun VentanaAtencion.totalFilas(): Int =
    (ChronoUnit.HOURS.between(desde, hasta) + 1).toInt()

/**
 * Índices de fila (0 = `ventana.desde`) ocupados en [fecha].
 *
 * Una fila `h` está ocupada si el intervalo local `[h, h+1)` se solapa ([seSolapan]) con:
 *
 * - un turno que **bloquea** el horario ([bloqueaHorario]) y que **arranca ese día**: es el
 *   mismo conjunto de turnos que pinta la grilla del día, que los consulta por `inicio`;
 * - un bloqueo, recortado naturalmente a la ventana del día (uno que cruza la medianoche
 *   ocupa filas en cada día que toca).
 *
 * Un turno y un bloqueo sobre la misma hora cuentan una sola fila: el resultado es un
 * conjunto. Un turno `CANCELADO` o `AUSENTE` no ocupa nada.
 *
 * Es la regla que antes vivía repartida en `TurnosViewModel` (recorte de bloqueos y
 * `proximaHoraLibre`), expresada sobre intervalos en lugar de "fila de inicio + cantidad de
 * filas". Como turnos y bloqueos están anclados a la hora en punto, las dos formulaciones dan
 * lo mismo.
 */
fun filasOcupadas(
    fecha: LocalDate,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
    ventana: VentanaAtencion,
): Set<Int> {
    val intervalos = intervalosQueOcupan(fecha, turnos, bloqueos, zona)
    if (intervalos.isEmpty()) return emptySet()
    return (0 until ventana.totalFilas()).filterTo(mutableSetOf()) { fila ->
        val inicioFila = inicioDeFila(fecha, fila, zona, ventana)
        val finFila = inicioDeFila(fecha, fila + 1, zona, ventana)
        intervalos.any { (inicio, fin) -> seSolapan(inicioFila, finFila, inicio, fin) }
    }
}

/**
 * Una [OcupacionDia] por cada fecha de [fechas], en el mismo orden, **también para los días
 * vacíos**: un resumen con huecos haría pensar que el día no existe.
 *
 * [turnos] y [bloqueos] pueden traer datos de todo el período: cada día toma lo suyo.
 */
fun calcularOcupacion(
    fechas: List<LocalDate>,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
    ventana: VentanaAtencion,
): List<OcupacionDia> = fechas.map { fecha ->
    val inicioVentana = inicioDeFila(fecha, 0, zona, ventana)
    val finVentana = inicioDeFila(fecha, ventana.totalFilas(), zona, ventana)
    OcupacionDia(
        fecha = fecha,
        turnos = turnos.count { bloqueaHorario(it.estado) && it.arrancaEl(fecha, zona) },
        horasOcupadas = filasOcupadas(fecha, turnos, bloqueos, zona, ventana).size,
        tieneBloqueo = bloqueos.any { seSolapan(inicioVentana, finVentana, it.inicio, it.fin) },
    )
}

private fun intervalosQueOcupan(
    fecha: LocalDate,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
): List<Pair<Instant, Instant>> =
    turnos
        .filter { bloqueaHorario(it.estado) && it.arrancaEl(fecha, zona) }
        .map { it.inicio to it.fin() } +
        bloqueos.map { it.inicio to it.fin }

private fun Turno.arrancaEl(fecha: LocalDate, zona: ZoneId): Boolean =
    inicio.atZone(zona).toLocalDate() == fecha

/** Inicio local de la fila [fila] de [fecha]; `fila == totalFilas` es el fin de la ventana. */
private fun inicioDeFila(fecha: LocalDate, fila: Int, zona: ZoneId, ventana: VentanaAtencion): Instant =
    fecha.atTime(ventana.desde).plusHours(fila.toLong()).atZone(zona).toInstant()
