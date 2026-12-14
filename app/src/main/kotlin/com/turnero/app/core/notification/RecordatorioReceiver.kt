package com.turnero.app.core.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Dispara la notificación de un turno cuando llega su alarma.
 *
 * **Relee el turno** antes de notificar (ver `ObtenerTurnoARecordarUseCase`): si se canceló,
 * se liberó o ya empezó, no notifica; si cambió, notifica la versión actual.
 *
 * `goAsync()` extiende la vida del broadcast mientras corre la lectura; `finish()` va en un
 * `finally` para que una excepción no deje el broadcast colgado hasta el ANR.
 */
class RecordatorioReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val turnoId = turnoIdDe(intent.data) ?: return
        val dependencias = EntryPointAccessors.fromApplication(
            context.applicationContext,
            RecordatoriosEntryPoint::class.java,
        )
        val pendiente = goAsync()
        dependencias.aplicacionScope().launch {
            try {
                dependencias.obtenerTurnoARecordar()(turnoId)
                    .onSuccess { turno -> turno?.let { dependencias.notificador().mostrar(it) } }
                    .onFailure { Timber.e(it, "No se pudo leer el turno %s para recordarlo", turnoId) }
            } finally {
                pendiente.finish()
            }
        }
    }
}
