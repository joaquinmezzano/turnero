package com.turnero.app.domain.recordatorio

import com.turnero.app.core.result.capturandoErrores
import javax.inject.Inject

/**
 * Cambia la anticipación. No reprograma nada por su cuenta: `CoordinadorRecordatorios`
 * observa la preferencia y reconcilia solo.
 */
class GuardarAnticipacionRecordatorioUseCase @Inject constructor(
    private val preferencias: PreferenciasRecordatorio,
) {
    suspend operator fun invoke(anticipacion: Anticipacion): Result<Unit> = capturandoErrores {
        preferencias.guardarAnticipacion(anticipacion)
    }
}
