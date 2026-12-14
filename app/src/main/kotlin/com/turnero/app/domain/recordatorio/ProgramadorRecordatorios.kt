package com.turnero.app.domain.recordatorio

/**
 * Programa los recordatorios en el sistema. Lo declara `domain`, lo implementa
 * `core/notification` con `AlarmManager`.
 *
 * El contrato es **reconciliar**, no "agregar" ni "quitar": recibe el conjunto completo de
 * recordatorios deseados y deja programados exactamente esos. Así cualquier disparador
 * (alta, edición, boot, cambio de zona, tick diario) usa el mismo camino y no hay estado
 * que pueda quedar desincronizado por un evento perdido.
 */
interface ProgramadorRecordatorios {
    suspend fun reconciliar(deseados: List<Recordatorio>)
}
