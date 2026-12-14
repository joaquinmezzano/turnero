package com.turnero.app.ui.screens.turnos

import java.time.DayOfWeek
import java.time.LocalDate

/** Vista activa de la agenda: la grilla de un día o un resumen de ocupación. */
enum class VistaAgenda { DIA, SEMANA, MES }

/**
 * Período `[desde, hasta]` (inclusivo) que muestra [vista] para la fecha ancla [fecha].
 *
 * - Día: la fecha misma.
 * - Semana: de lunes a domingo (es-AR arranca el lunes).
 * - Mes: del 1 al último día del mes.
 */
fun periodoDe(vista: VistaAgenda, fecha: LocalDate): Pair<LocalDate, LocalDate> = when (vista) {
    VistaAgenda.DIA -> fecha to fecha
    VistaAgenda.SEMANA -> fecha.with(DayOfWeek.MONDAY).let { lunes -> lunes to lunes.plusDays(DIAS_SEMANA - 1L) }
    VistaAgenda.MES -> fecha.withDayOfMonth(1) to fecha.withDayOfMonth(fecha.lengthOfMonth())
}

/** Fecha ancla desplazada [pasos] períodos de [vista]: ±1 día, semana o mes. */
fun desplazar(vista: VistaAgenda, fecha: LocalDate, pasos: Long): LocalDate = when (vista) {
    VistaAgenda.DIA -> fecha.plusDays(pasos)
    VistaAgenda.SEMANA -> fecha.plusWeeks(pasos)
    // `plusMonths` recorta al último día válido: 31/01 + 1 mes = 28/02 (o 29/02).
    VistaAgenda.MES -> fecha.plusMonths(pasos)
}

const val DIAS_SEMANA = 7
