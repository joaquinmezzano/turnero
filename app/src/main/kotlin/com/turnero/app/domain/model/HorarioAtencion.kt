package com.turnero.app.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.util.UUID

/**
 * Horario de atención de un día de la semana: **una** franja `[horaInicio, horaFin)`.
 *
 * `horaFin` es **exclusiva**, igual que el fin de un bloqueo: un horario de 09:00 a 18:00
 * admite turnos que arrancan de 09:00 a 17:00. Los dos extremos son horas en punto (la hora
 * es la unidad de reserva).
 *
 * `abierto = false` es un día cerrado **explícito**. Un día sin fila no está cerrado: usa
 * [VENTANA_POR_DEFECTO] (ver [HorarioSemanal]). Cuando el día está cerrado, `horaInicio` y
 * `horaFin` se conservan igual, para que volver a abrirlo recupere el horario anterior.
 *
 * Soft delete por contrato (AGENTS.md), aunque esta tabla no se borra: se edita en el lugar.
 */
data class HorarioAtencion(
    val id: UUID,
    val diaSemana: DayOfWeek,
    val abierto: Boolean,
    val horaInicio: LocalTime,
    val horaFin: LocalTime,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant?,
)

/**
 * Ventana de turnos que define este horario, o `null` si el día está cerrado.
 *
 * `VentanaAtencion.hasta` es la última hora de **inicio** (inclusiva) y `horaFin` es el
 * cierre (exclusivo): por eso se resta una hora.
 */
fun HorarioAtencion.ventana(): VentanaAtencion? =
    if (abierto) VentanaAtencion(desde = horaInicio, hasta = horaFin.minusHours(1)) else null

/**
 * Horario efectivo de los 7 días de la semana.
 *
 * Guarda las filas tal como están en la base (y no solo las ventanas) porque la pantalla de
 * horarios necesita las horas de un día cerrado para mostrarlas al reabrirlo.
 *
 * - Día con fila abierta: su ventana.
 * - Día con fila cerrada: `null`.
 * - Día sin fila: [VENTANA_POR_DEFECTO]. Así una instalación nueva se comporta igual que
 *   antes del Slice 6, sin sembrar datos.
 */
data class HorarioSemanal(private val horarios: Map<DayOfWeek, HorarioAtencion> = emptyMap()) {

    /** Ventana de turnos de [dia], o `null` si está cerrado. */
    fun ventana(dia: DayOfWeek): VentanaAtencion? =
        horarios[dia]?.ventana() ?: VENTANA_POR_DEFECTO.takeIf { dia !in horarios }

    /** Fila guardada de [dia], o `null` si nunca se configuró. */
    fun horario(dia: DayOfWeek): HorarioAtencion? = horarios[dia]

    companion object {
        /** Arma el horario a partir de las filas vivas. Si hubiera dos del mismo día, gana la última. */
        fun desde(horarios: List<HorarioAtencion>): HorarioSemanal =
            HorarioSemanal(horarios.filter { it.deletedAt == null }.associateBy { it.diaSemana })
    }
}

/** Primera hora de inicio admitida al configurar un horario. */
val HORA_MINIMA_HORARIO: LocalTime = LocalTime.of(6, 0)

/** Último cierre admitido (exclusivo). Con él, la última hora de inicio posible es 22:00. */
val HORA_MAXIMA_HORARIO: LocalTime = LocalTime.of(23, 0)
