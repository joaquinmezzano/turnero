package com.turnero.app.domain.model

/**
 * Atajo de [seSolapan] para dos [Bloqueo] completos.
 *
 * La regla de interseccion **no se duplica**: la comparte con [Turno.seSolapaCon]. Tener una
 * sola definicion es lo que garantiza que un bloqueo y un turno que se tocan en el borde no
 * se consideren en conflicto por dos caminos distintos.
 */
fun Bloqueo.seSolapaCon(otro: Bloqueo): Boolean = seSolapan(inicio, fin, otro.inicio, otro.fin)

/** `true` si el bloqueo choca con el turno en su intervalo semiabierto. */
fun Bloqueo.seSolapaCon(turno: Turno): Boolean = seSolapan(inicio, fin, turno.inicio, turno.fin())
