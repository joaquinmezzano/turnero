package com.turnero.app.ui.screens.turnos

import androidx.annotation.StringRes
import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.model.OcupacionDia
import com.turnero.app.domain.model.Turno
import java.time.LocalDate
import java.time.LocalTime

/**
 * Turno ya enriquecido para la grilla: fila en la que arranca, celdas que ocupa y los
 * datos del cliente/servicio que la celda tiene que pintar.
 *
 * `horaInicio` y `horaFin` se calculan acá con la zona inyectada y no en la pantalla:
 * la grilla muestra la hora real de fin (`inicio + duracionMin`), que puede ser distinta
 * de la hora de la fila siguiente cuando el turno ocupa varias celdas o termina después
 * de las 22:00 (ver spec §7).
 */
data class TurnoConFila(
    val turno: Turno,
    val filaInicio: Int,
    val filasOcupadas: Int,
    val clienteNombre: String,
    val servicioNombre: String,
    /** ARGB del servicio, para pintar el chip con su color (spec §7). `null` si el servicio ya no existe. */
    val servicioColor: Int?,
    val horaInicio: LocalTime,
    val horaFin: LocalTime,
)

/**
 * Bloqueo recortado a las filas visibles de la agenda del día ([RangoGrilla]).
 *
 * `filaInicio` y `filasOcupadas` son la posición dentro de la grilla: un bloqueo que
 * empezó ayer entra desde la fila 0 y uno que termina mañana llega hasta la última.
 *
 * Las fechas y horas locales del rango **completo** se guardan aparte porque el diálogo de
 * edición muestra el bloqueo entero, no el recorte del día visible.
 */
data class BloqueoConFila(
    val bloqueo: Bloqueo,
    val filaInicio: Int,
    val filasOcupadas: Int,
    val fechaInicio: LocalDate,
    val horaInicio: LocalTime,
    val fechaFin: LocalDate,
    val horaFin: LocalTime,
)

data class TurnosUiState(
    /**
     * Fecha **ancla**. En Día es la fecha visible; en Semana, cualquier día de la semana; en
     * Mes, cualquier día del mes (ver [periodoDe]).
     */
    val fecha: LocalDate,
    /** Hoy, según el reloj y la zona inyectados. La UI lo resalta en los resúmenes. */
    val hoy: LocalDate = fecha,
    /** Vista activa; arranca en [VistaAgenda.DIA]. */
    val vista: VistaAgenda = VistaAgenda.DIA,
    /**
     * Desde qué resumen se abrió el día visible, para que "atrás" vuelva a él. `null` si el
     * día no se abrió desde un resumen.
     */
    val vistaOrigen: VistaAgenda? = null,
    /** Ocupación de cada día del período en Semana/Mes; vacío en Día. */
    val resumen: List<OcupacionDia> = emptyList(),
    /** Hora de la primera fila de la grilla del día (ver [rangoDeGrilla]). */
    val horaInicioGrilla: LocalTime = LocalTime.of(8, 0),
    /** Filas de la grilla del día. 0 si el día está cerrado y no tiene turnos. */
    val totalFilas: Int = 15,
    /** Filas de la grilla fuera del horario de atención: se pintan atenuadas, sin menú. */
    val filasFueraDeHorario: Set<Int> = emptySet(),
    /** El horario de atención marca el día visible como cerrado. */
    val cerrado: Boolean = false,
    val turnos: List<TurnoConFila> = emptyList(),
    val bloqueos: List<BloqueoConFila> = emptyList(),
    /**
     * Próxima hora libre del día visible, calculada al cargar la agenda.
     *
     * Es el primer hueco del día ([com.turnero.app.domain.model.huecosDisponibles]). `null`
     * significa que el FAB no puede sugerir un alta: el día es pasado, está cerrado o no queda
     * ningún hueco.
     */
    val proximaHoraLibre: LocalTime? = null,
    val cargando: Boolean = true,
    /**
     * Error **persistente** de lectura. El `catch` que lo llena es terminal y deja `turnos`,
     * `bloqueos` y `resumen` vacíos: la pantalla muestra un cartel con "Reintentar" en vez de
     * una grilla que mentiría 15 horas libres o un resumen que afirmaría "semana libre". Lo
     * limpia `TurnosViewModel.reintentar()`, en cualquiera de las tres vistas.
     *
     * No hay error transitorio de escritura con snackbar: la única escritura de esta
     * pantalla es la de bloqueos, y su error se muestra inline en el diálogo
     * ([DialogoBloqueo.errorRes]).
     */
    @StringRes val errorCargaRes: Int? = null,
    /** Diálogo de bloqueo abierto, o `null`. Vive acá para sobrevivir a la rotación. */
    val dialogo: DialogoBloqueo? = null,
)

/**
 * Estado del diálogo de alta / edición de bloqueos.
 *
 * Vive en el ViewModel y no en el composable: así sobrevive a un cambio de configuración, y
 * la escritura corre en `viewModelScope` en vez de cancelarse con la composición.
 *
 * [guardando] es la guarda contra el doble toque: mientras hay una escritura en curso, el
 * ViewModel ignora otro guardar/eliminar y el diálogo deshabilita sus botones.
 */
sealed interface DialogoBloqueo {
    @get:StringRes
    val errorRes: Int?
    val guardando: Boolean

    data class Nuevo(
        val hora: LocalTime,
        @StringRes override val errorRes: Int? = null,
        override val guardando: Boolean = false,
    ) : DialogoBloqueo

    data class Editar(
        val bloqueo: BloqueoConFila,
        @StringRes override val errorRes: Int? = null,
        override val guardando: Boolean = false,
    ) : DialogoBloqueo
}
