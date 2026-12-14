package com.turnero.app.core.notification

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import java.util.UUID

/** Extra con el id del turno (texto) que lleva el intent de la notificación a `MainActivity`. */
const val EXTRA_TURNO_ID = "com.turnero.app.extra.TURNO_ID"

/** Acción del intent explícito del tick diario hacia `ReprogramarReceiver`. */
const val ACCION_TICK_RECORDATORIOS = "com.turnero.app.action.TICK_RECORDATORIOS"

/** Acción del intent explícito de cada alarma hacia `RecordatorioReceiver`. */
const val ACCION_RECORDATORIO = "com.turnero.app.action.RECORDATORIO"

private const val ESQUEMA = "turnero"
private const val HOST_RECORDATORIO = "recordatorio"

/**
 * `turnero://recordatorio/<uuid>`: la identidad del `PendingIntent` de un turno.
 *
 * `Intent.filterEquals` ignora los extras, así que dos alarmas con el mismo componente y
 * distinto extra serían **el mismo** `PendingIntent` y la segunda pisaría a la primera. El
 * `data` sí entra en la comparación: con un URI por turno, reprogramar es idempotente y
 * cancelar no necesita un request code.
 */
fun uriRecordatorio(turnoId: UUID): Uri = "$ESQUEMA://$HOST_RECORDATORIO/$turnoId".toUri()

/** Id del turno de un `turnero://recordatorio/<uuid>`, o `null` si el URI no es válido. */
fun turnoIdDe(uri: Uri?): UUID? {
    if (uri?.scheme != ESQUEMA || uri.host != HOST_RECORDATORIO) return null
    val segmento = uri.lastPathSegment ?: return null
    return try {
        UUID.fromString(segmento)
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** Intent explícito de la alarma de un turno. */
fun intentRecordatorio(context: Context, turnoId: UUID): Intent =
    Intent(context, RecordatorioReceiver::class.java)
        .setAction(ACCION_RECORDATORIO)
        .setData(uriRecordatorio(turnoId))

/** Intent explícito del tick diario. */
fun intentTickDiario(context: Context): Intent =
    Intent(context, ReprogramarReceiver::class.java).setAction(ACCION_TICK_RECORDATORIOS)

/** Id del turno que trae el intent de una notificación, o `null` si no lo trae o no es válido. */
fun turnoIdDeNotificacion(intent: Intent?): UUID? {
    val texto = intent?.getStringExtra(EXTRA_TURNO_ID) ?: return null
    return try {
        UUID.fromString(texto)
    } catch (_: IllegalArgumentException) {
        null
    }
}
