package com.turnero.app.ui.screens.turnos

import com.turnero.app.domain.usecase.ActualizarBloqueoUseCase
import com.turnero.app.domain.usecase.CrearBloqueoUseCase
import com.turnero.app.domain.usecase.EliminarBloqueoUseCase
import javax.inject.Inject

/**
 * Las tres escrituras de bloqueos que usa la agenda, agrupadas.
 *
 * Existe para que `TurnosViewModel` no pase el límite de parámetros de constructor de
 * detekt al sumar el horario de atención (Slice 6): agrupar es más honesto que suprimir la
 * regla, y las tres van siempre juntas (el diálogo de bloqueo).
 */
class AccionesBloqueo @Inject constructor(
    val crear: CrearBloqueoUseCase,
    val actualizar: ActualizarBloqueoUseCase,
    val eliminar: EliminarBloqueoUseCase,
)
