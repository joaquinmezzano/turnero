package com.turnero.app.core.notification

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.turnero.app.R
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.domain.recordatorio.TurnoParaRecordatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * Publica la notificación de un turno: "Turno a las 10:00 · Ana Pérez · Corte".
 *
 * Al tocarla abre la actividad de arranque con [EXTRA_TURNO_ID]; `MainActivity` navega al
 * detalle. Se usa el intent de lanzamiento del paquete y no `MainActivity::class` para que
 * `core` no dependa de la actividad.
 */
class NotificadorRecordatorio @Inject constructor(
    @ApplicationContext private val context: Context,
    private val zonaHoraria: ZonaHorariaProvider,
) {

    // El permiso se chequea en `notificacionesPermitidas()`, que lint no sabe seguir.
    @SuppressLint("MissingPermission")
    fun mostrar(turno: TurnoParaRecordatorio) {
        if (!context.notificacionesPermitidas()) return

        val hora = turno.inicio.atZone(zonaHoraria.zona()).toLocalTime().format(FORMATO_HORA)
        val texto = context.getString(
            R.string.recordatorio_texto,
            hora,
            turno.clienteNombre,
            turno.servicioNombre,
        )
        val notificacion = NotificationCompat.Builder(context, CanalesNotificacion.RECORDATORIOS_TURNOS)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(context.getString(R.string.recordatorio_titulo))
            .setContentText(texto)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(abrirDetalle(turno))
            .build()
        NotificationManagerCompat.from(context).notify(turno.turnoId.hashCode(), notificacion)
    }

    private fun abrirDetalle(turno: TurnoParaRecordatorio): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        intent.putExtra(EXTRA_TURNO_ID, turno.turnoId.toString())
            .setData(uriRecordatorio(turno.turnoId))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
