package com.turnero.app.testing

import com.turnero.app.domain.recordatorio.ProgramadorRecordatorios
import com.turnero.app.domain.recordatorio.Recordatorio

/**
 * Falso de [ProgramadorRecordatorios]: registra cada reconciliacion y mantiene el conjunto
 * "programado", que es lo que el `AlarmManager` tendria despues de reconciliar.
 */
class FakeProgramadorRecordatorios : ProgramadorRecordatorios {

    /** Cada lista recibida por [reconciliar], en orden. */
    val reconciliaciones = mutableListOf<List<Recordatorio>>()

    /** Lo programado tras la ultima reconciliacion. */
    val programados: List<Recordatorio> get() = reconciliaciones.lastOrNull().orEmpty()

    /** Fallo forzado de la proxima reconciliacion. `null` = funciona. */
    var fallo: Throwable? = null

    override suspend fun reconciliar(deseados: List<Recordatorio>) {
        fallo?.let { throw it }
        reconciliaciones += deseados
    }
}
