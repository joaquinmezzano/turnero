package com.turnero.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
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
    /** Filas de la ventana tapadas por un turno que bloquea o por un bloqueo. 0..[horasDisponibles]. */
    val horasOcupadas: Int,
    val tieneBloqueo: Boolean,
    /**
     * Filas de la ventana de ese día según el horario de atención: el denominador de la
     * ocupación. 0 si el día está cerrado.
     */
    val horasDisponibles: Int,
    /** El horario de atención marca el día como cerrado. */
    val cerrado: Boolean,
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
 * Índices de fila (0 = `ventana.desde`) ocupados en [fecha]. Con [ventana] `null` (día
 * cerrado) no hay filas, y el conjunto es vacío.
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
    ventana: VentanaAtencion?,
): Set<Int> {
    if (ventana == null) return emptySet()
    val intervalos = intervalosQueOcupan(fecha, turnos, bloqueos, zona)
    if (intervalos.isEmpty()) return emptySet()
    return (0 until ventana.totalFilas()).filterTo(mutableSetOf()) { fila ->
        val inicioFila = inicioDeFila(fecha, fila, zona, ventana)
        val finFila = inicioDeFila(fecha, fila + 1, zona, ventana)
        intervalos.any { (inicio, fin) -> seSolapan(inicioFila, finFila, inicio, fin) }
    }
}

/**
 * Horas de inicio de la ventana de [fecha] que siguen libres: ni ocupadas ([filasOcupadas]) ni
 * en el pasado respecto de [ahora]. Con el día cerrado ([ventana] `null`), lista vacía.
 *
 * Es la definición de "hueco" del Slice 6, compartida por `ObtenerHuecosDisponiblesUseCase`
 * y por la sugerencia del FAB de la agenda.
 */
fun huecosDisponibles(
    fecha: LocalDate,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
    ventana: VentanaAtencion?,
    ahora: Instant,
): List<LocalTime> {
    if (ventana == null) return emptyList()
    val ocupadas = filasOcupadas(fecha, turnos, bloqueos, zona, ventana)
    return (0 until ventana.totalFilas())
        .filter { fila -> fila !in ocupadas && !inicioDeFila(fecha, fila, zona, ventana).isBefore(ahora) }
        .map { fila -> ventana.desde.plusHours(fila.toLong()) }
}

/**
 * Una [OcupacionDia] por cada fecha de [fechas], en el mismo orden, **también para los días
 * vacíos**: un resumen con huecos haría pensar que el día no existe.
 *
 * Cada fecha usa la ventana de su día de la semana según [horario]. Un día cerrado tiene 0
 * horas disponibles y 0 ocupadas, pero sigue contando sus turnos (los agendados antes de
 * cerrarlo no desaparecen) y marca bloqueo si alguno toca el día entero.
 *
 * [turnos] y [bloqueos] pueden traer datos de todo el período: cada día toma lo suyo.
 */
fun calcularOcupacion(
    fechas: List<LocalDate>,
    turnos: List<Turno>,
    bloqueos: List<Bloqueo>,
    zona: ZoneId,
    horario: HorarioSemanal,
): List<OcupacionDia> = fechas.map { fecha ->
    val ventana = horario.ventana(fecha.dayOfWeek)
    val (inicioRango, finRango) = if (ventana != null) {
        inicioDeFila(fecha, 0, zona, ventana) to inicioDeFila(fecha, ventana.totalFilas(), zona, ventana)
    } else {
        fecha.atStartOfDay(zona).toInstant() to fecha.plusDays(1).atStartOfDay(zona).toInstant()
    }
    OcupacionDia(
        fecha = fecha,
        turnos = turnos.count { bloqueaHorario(it.estado) && it.arrancaEl(fecha, zona) },
        horasOcupadas = filasOcupadas(fecha, turnos, bloqueos, zona, ventana).size,
        tieneBloqueo = bloqueos.any { seSolapan(inicioRango, finRango, it.inicio, it.fin) },
        horasDisponibles = ventana?.totalFilas() ?: 0,
        cerrado = ventana == null,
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
