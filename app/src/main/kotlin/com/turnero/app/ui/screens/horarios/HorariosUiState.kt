package com.turnero.app.ui.screens.horarios

import androidx.annotation.StringRes
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Horario de un día tal como lo pinta la fila de la pantalla.
 *
 * Un día sin fila guardada se muestra abierto con la ventana por defecto (08:00–23:00), que
 * es exactamente lo que rige para él (ver `HorarioSemanal`).
 */
data class HorarioDiaUi(
    val dia: DayOfWeek,
    val abierto: Boolean,
    val horaInicio: LocalTime,
    /** Cierre, exclusivo. */
    val horaFin: LocalTime,
)

data class HorariosUiState(
    /** Los 7 días, de lunes a domingo. Vacío mientras carga. */
    val dias: List<HorarioDiaUi> = emptyList(),
    /**
     * Error del último guardado de cada día, inline en su fila. Se limpia al guardar bien ese
     * mismo día. Vive aparte de [dias] porque `dias` se reemplaza en cada emisión de la base.
     */
    val errores: Map<DayOfWeek, Int> = emptyMap(),
    val cargando: Boolean = true,
    /** Error **persistente** de lectura; lo limpia `reintentar()`. */
    @StringRes val errorCargaRes: Int? = null,
)
