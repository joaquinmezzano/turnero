package com.turnero.app.domain.recordatorio

import com.turnero.app.core.result.capturandoErrores
import javax.inject.Inject

/** Registra que la agenda ya pidió el permiso, para no volver a pedirlo al entrar. */
class MarcarPermisoNotificacionesPedidoUseCase @Inject constructor(
    private val preferencias: PreferenciasRecordatorio,
) {
    suspend operator fun invoke(): Result<Unit> = capturandoErrores {
        preferencias.marcarPermisoNotificacionesPedido()
    }
}
