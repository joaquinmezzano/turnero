package com.turnero.app.domain.model

import java.time.LocalTime

/**
 * Franja horaria en la que se pueden iniciar turnos **en un día concreto**.
 *
 * Desde el Slice 6 sale del [HorarioAtencion] del día de la semana (ver [HorarioSemanal]);
 * los use cases la leen del repositorio para la fecha del turno.
 *
 * Solo importa la **hora de inicio**: un turno puede terminar despues de [hasta]. `hasta`
 * es inclusive como hora de inicio.
 */
data class VentanaAtencion(
    val desde: LocalTime,
    val hasta: LocalTime,
)

/**
 * 08:00 a 22:00 (cierre 23:00): la ventana de un día **sin** horario configurado. Es la misma
 * que tenía el MVP antes del Slice 6, así que una instalación nueva no cambia de conducta.
 */
val VENTANA_POR_DEFECTO = VentanaAtencion(
    desde = LocalTime.of(8, 0),
    hasta = LocalTime.of(22, 0),
)
