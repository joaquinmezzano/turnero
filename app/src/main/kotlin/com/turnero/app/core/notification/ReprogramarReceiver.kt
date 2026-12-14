package com.turnero.app.core.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Vuelve a reconciliar los recordatorios cuando las alarmas pudieron perderse o correrse:
 * reinicio, actualización de la app, cambio de hora o de zona, y el tick diario.
 *
 * Las alarmas **no sobreviven al reinicio** ni a la reinstalación: sin este receptor el
 * feature se rompería en silencio (AGENTS.md). En esos dos casos también se reprograma el
 * tick diario, que se pierde con ellas.
 *
 * Es `exported` porque los broadcasts de sistema lo exigen; por eso solo atiende a las
 * acciones de [ACCIONES] y todas terminan en la misma reconciliación idempotente.
 */
class ReprogramarReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val accion = intent.action ?: return
        if (accion !in ACCIONES) return
        val dependencias = EntryPointAccessors.fromApplication(
            context.applicationContext,
            RecordatoriosEntryPoint::class.java,
        )
        val pendiente = goAsync()
        dependencias.aplicacionScope().launch {
            try {
                if (accion in ACCIONES_QUE_BORRAN_ALARMAS) dependencias.alarmas().programarTickDiario()
                dependencias.sincronizarRecordatorios()()
                    .onFailure { Timber.e(it, "No se pudieron reprogramar los recordatorios (%s)", accion) }
            } finally {
                pendiente.finish()
            }
        }
    }

    private companion object {
        val ACCIONES_QUE_BORRAN_ALARMAS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
        val ACCIONES = ACCIONES_QUE_BORRAN_ALARMAS + setOf(
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACCION_TICK_RECORDATORIOS,
        )
    }
}
