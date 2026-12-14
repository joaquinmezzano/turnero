package com.turnero.app.ui.screens.turnos

import androidx.annotation.StringRes
import com.turnero.app.domain.model.Cliente
import com.turnero.app.domain.model.HorarioSemanal
import com.turnero.app.domain.model.Servicio
import com.turnero.app.domain.model.totalFilas
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * Estado del editor de turno (alta y edición comparten pantalla).
 *
 * `turnoId != null` ⇒ modo edición: se precargan los datos del turno.
 * `fecha`/`hora` vienen fijados desde la grilla de turnos, o se navegan desde la ficha
 * del cliente (la hora siempre entre las horas agendables, en punto).
 *
 * `fecha` **no tiene default** a propósito: el único camino a su valor es el
 * `ClockProvider` inyectado (o el argumento de la ruta), nunca `LocalDate.now()`.
 */
data class TurnoEditorUiState(
    val turnoId: UUID? = null,
    val fecha: LocalDate,
    val hora: LocalTime = LocalTime.of(8, 0),
    val clienteId: UUID? = null,
    val servicioId: UUID? = null,
    val notas: String = "",
    val clientes: List<Cliente> = emptyList(),
    val servicios: List<Servicio> = emptyList(),
    /** Horario de atención vigente. Hasta que llegue, rige el por defecto (día sin fila). */
    val horario: HorarioSemanal = HorarioSemanal(),
    val cargando: Boolean = false,
    @StringRes val errorRes: Int? = null,
) {
    /**
     * Horas de inicio de la ventana de atención de [fecha], en punto. Vacía si el día está
     * cerrado. Es feedback para elegir; la validación autoritativa sigue en el use case.
     */
    val horasDisponibles: List<LocalTime>
        get() {
            val ventana = horario.ventana(fecha.dayOfWeek) ?: return emptyList()
            return (0 until ventana.totalFilas()).map { ventana.desde.plusHours(it.toLong()) }
        }
}
