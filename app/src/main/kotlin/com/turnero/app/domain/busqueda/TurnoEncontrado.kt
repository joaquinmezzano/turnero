package com.turnero.app.domain.busqueda

import com.turnero.app.domain.model.Turno

/**
 * Turno con los nombres de su cliente y su servicio, para la lista de resultados.
 *
 * Los nombres salen de `JOIN`s que **no** filtran `deletedAt` de clientes ni servicios: un
 * turno de un cliente dado de baja sigue existiendo y tiene que poder encontrarse (mismo
 * criterio que `TurnoConServicio`).
 */
data class TurnoEncontrado(
    val turno: Turno,
    val clienteNombre: String,
    val servicioNombre: String,
    val servicioColor: Int?,
)
