package com.turnero.app.data.repository

import com.turnero.app.domain.model.ESTADOS_QUE_BLOQUEAN

/**
 * Los estados bloqueantes viajan como nombres porque `estado` es TEXT en la base.
 *
 * Lo comparten el repositorio de turnos (chequeo de solapamiento) y el de bloqueos (chequeo
 * contra turnos). Se calcula una sola vez: el conjunto no cambia en ejecucion y las queries
 * lo necesitan en cada llamada.
 */
internal val NOMBRES_DE_LOS_ESTADOS_QUE_BLOQUEAN: List<String> =
    ESTADOS_QUE_BLOQUEAN.map { it.name }
