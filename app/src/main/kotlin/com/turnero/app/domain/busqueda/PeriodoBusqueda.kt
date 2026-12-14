package com.turnero.app.domain.busqueda

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Ventana temporal de la búsqueda.
 *
 * Los períodos relativos ("próximos", "pasados") se resuelven contra el `ahora` del momento
 * en que se arma la consulta, no contra el de la apertura de la pantalla.
 */
sealed interface PeriodoBusqueda {

    /** Desde ahora en adelante, del más cercano al más lejano. */
    data object Proximos : PeriodoBusqueda

    /** Hasta ahora, del más reciente al más viejo. */
    data object Pasados : PeriodoBusqueda

    /** Sin límite, del más reciente al más viejo. */
    data object Todos : PeriodoBusqueda

    /** Días locales `desde..hasta`, **ambos incluidos**, en orden cronológico. */
    data class Rango(val desde: LocalDate, val hasta: LocalDate) : PeriodoBusqueda {
        init {
            require(!hasta.isBefore(desde)) { "El rango termina ($hasta) antes de empezar ($desde)" }
        }
    }
}

/** `[desde, hasta)` en instantes; `null` = sin límite de ese lado. */
data class VentanaBusqueda(val desde: Instant?, val hasta: Instant?)

fun PeriodoBusqueda.ventana(ahora: Instant, zona: ZoneId): VentanaBusqueda = when (this) {
    PeriodoBusqueda.Proximos -> VentanaBusqueda(desde = ahora, hasta = null)
    PeriodoBusqueda.Pasados -> VentanaBusqueda(desde = null, hasta = ahora)
    PeriodoBusqueda.Todos -> VentanaBusqueda(desde = null, hasta = null)
    is PeriodoBusqueda.Rango -> VentanaBusqueda(
        desde = desde.atStartOfDay(zona).toInstant(),
        hasta = hasta.plusDays(1).atStartOfDay(zona).toInstant(),
    )
}

/** Mirando hacia atrás, lo primero que interesa es lo más reciente. */
val PeriodoBusqueda.descendente: Boolean
    get() = this == PeriodoBusqueda.Pasados || this == PeriodoBusqueda.Todos
