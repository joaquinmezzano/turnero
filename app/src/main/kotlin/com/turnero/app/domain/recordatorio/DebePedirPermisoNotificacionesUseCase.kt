package com.turnero.app.domain.recordatorio

import com.turnero.app.core.result.capturandoErrores
import javax.inject.Inject

/**
 * `true` si la agenda todavía no le pidió el permiso de notificaciones al usuario.
 *
 * Solo responde "ya se pidió o no": si el permiso está concedido lo decide la pantalla,
 * porque es un dato de Android.
 */
class DebePedirPermisoNotificacionesUseCase @Inject constructor(
    private val preferencias: PreferenciasRecordatorio,
) {
    suspend operator fun invoke(): Result<Boolean> = capturandoErrores {
        !preferencias.permisoNotificacionesPedido()
    }
}
