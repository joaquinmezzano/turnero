package com.turnero.app.core.notification

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.turnero.app.R

/**
 * Canales de notificación de la app. Se crean en `TurneroApp.onCreate()` (ver AGENTS.md):
 * crear un canal que ya existe es un no-op, así que llamarlo en cada arranque es seguro y
 * actualiza nombre y descripción si cambió el idioma.
 */
object CanalesNotificacion {

    /** Recordatorios de turnos. `IMPORTANCE_HIGH`: tiene que sonar y asomar como heads-up. */
    const val RECORDATORIOS_TURNOS = "recordatorios_turnos"

    /** Avisos generales de la app. Reservado; todavía no publica nada. */
    const val SISTEMA = "sistema"

    fun crear(context: Context) {
        val recordatorios = NotificationChannelCompat
            .Builder(RECORDATORIOS_TURNOS, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.canal_recordatorios_nombre))
            .setDescription(context.getString(R.string.canal_recordatorios_descripcion))
            .build()
        val sistema = NotificationChannelCompat
            .Builder(SISTEMA, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(context.getString(R.string.canal_sistema_nombre))
            .setDescription(context.getString(R.string.canal_sistema_descripcion))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannelsCompat(listOf(recordatorios, sistema))
    }
}
