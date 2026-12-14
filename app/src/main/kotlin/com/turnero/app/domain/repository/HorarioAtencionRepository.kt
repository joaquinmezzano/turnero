package com.turnero.app.domain.repository

import com.turnero.app.domain.model.HorarioAtencion
import com.turnero.app.domain.model.HorarioSemanal
import com.turnero.app.domain.model.VentanaAtencion
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

/**
 * Contrato de persistencia del horario de atención. Lo declara `domain`, lo implementa `data`.
 *
 * Hay a lo sumo una fila viva por día de la semana: [guardar] es un upsert por día.
 */
interface HorarioAtencionRepository {

    /** Horario efectivo de la semana, re-emitido ante cada cambio. */
    fun observarSemana(): Flow<HorarioSemanal>

    /**
     * Ventana de turnos de [dia]: la del horario guardado, [com.turnero.app.domain.model.VENTANA_POR_DEFECTO]
     * si el día no tiene fila, o `null` si está cerrado.
     */
    suspend fun obtenerVentana(dia: DayOfWeek): Result<VentanaAtencion?>

    /**
     * Upsert por `diaSemana`: si ya hay una fila viva de ese día se actualiza (conservando su
     * `id` y su `createdAt`); si no, se inserta [horario] tal cual.
     */
    suspend fun guardar(horario: HorarioAtencion): Result<Unit>
}
