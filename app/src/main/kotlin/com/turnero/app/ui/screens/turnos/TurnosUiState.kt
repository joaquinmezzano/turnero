package com.turnero.app.ui.screens.turnos

import androidx.annotation.StringRes
import com.turnero.app.domain.model.Bloqueo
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
 * Bloqueo recortado a la ventana visible de la agenda, `[08:00, 23:00)` local.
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
    val fecha: LocalDate,
    val turnos: List<TurnoConFila> = emptyList(),
    val bloqueos: List<BloqueoConFila> = emptyList(),
    /**
     * Próxima hora libre del día visible, calculada al cargar la agenda.
     *
     * `null` significa que el FAB no puede sugerir un alta: el día es pasado o no queda
     * ninguna celda libre.
     */
    val proximaHoraLibre: LocalTime? = null,
    val cargando: Boolean = true,
    /**
     * Error **persistente** de lectura. El `catch` que lo llena es terminal y deja `turnos`
     * vacío: la pantalla muestra un cartel con "Reintentar" en vez de una grilla que
     * mentiría 15 horas libres. Lo limpia `TurnosViewModel.reintentar()`.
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
