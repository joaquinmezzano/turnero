package com.turnero.app.domain.recordatorio

import kotlinx.coroutines.flow.Flow

/**
 * Preferencias de recordatorios. Lo declara `domain`, lo implementa `data` con DataStore.
 */
interface PreferenciasRecordatorio {

    /** Anticipación vigente; emite de nuevo cada vez que cambia. */
    val anticipacion: Flow<Anticipacion>

    suspend fun guardarAnticipacion(anticipacion: Anticipacion)

    /** `true` si ya se le pidió al usuario el permiso de notificaciones al entrar a la agenda. */
    suspend fun permisoNotificacionesPedido(): Boolean

    suspend fun marcarPermisoNotificacionesPedido()
}
