package com.turnero.app.core.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import com.turnero.app.domain.recordatorio.ProgramadorRecordatorios
import com.turnero.app.domain.recordatorio.Recordatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación de [ProgramadorRecordatorios] con `AlarmManager`.
 *
 * `AlarmManager` no deja listar las alarmas propias, así que el conjunto de `turnoId` con
 * alarma vigente se guarda en un `SharedPreferences` privado. Reconciliar es:
 * 1. cancelar los ids registrados que ya no están deseados;
 * 2. (re)programar todos los deseados — idempotente por el URI del intent (ver
 *    [uriRecordatorio]) y `FLAG_UPDATE_CURRENT`;
 * 3. guardar el conjunto nuevo.
 *
 * El `Mutex` serializa al coordinador y a los broadcasts, que pueden reconciliar a la vez.
 *
 * **Nunca se llama a `setExactAndAllowWhileIdle` sin `canScheduleExactAlarms()`** (AGENTS.md):
 * sin permiso se cae a `setAndAllowWhileIdle`, que puede llegar con algunos minutos de demora.
 */
@Singleton
class AlarmProgramadorRecordatorios @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProgramadorRecordatorios {

    private val alarmManager: AlarmManager = checkNotNull(context.getSystemService(AlarmManager::class.java))

    private val registro = context.getSharedPreferences(ARCHIVO_REGISTRO, Context.MODE_PRIVATE)

    private val mutex = Mutex()

    override suspend fun reconciliar(deseados: List<Recordatorio>) = mutex.withLock {
        val vigentes = registro.getStringSet(CLAVE_IDS, emptySet()).orEmpty()
        val idsDeseados = deseados.map { it.turnoId.toString() }.toSet()

        (vigentes - idsDeseados).forEach { id -> cancelar(UUID.fromString(id)) }
        deseados.forEach { programar(it) }

        registro.edit { putStringSet(CLAVE_IDS, idsDeseados) }
    }

    /**
     * Tick diario inexacto que corre la ventana de 30 días. No necesita permiso. Si ya está
     * programado no se toca: reprogramarlo en cada arranque lo correría hacia adelante y un
     * usuario que abre la app todos los días nunca lo vería disparar (aunque tampoco lo
     * necesitaría, porque el arranque ya sincroniza).
     */
    fun programarTickDiario() {
        val existente = PendingIntent.getBroadcast(
            context,
            REQUEST_TICK,
            intentTickDiario(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existente != null) return
        val tick = PendingIntent.getBroadcast(
            context,
            REQUEST_TICK,
            intentTickDiario(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_DAY,
            AlarmManager.INTERVAL_DAY,
            tick,
        )
    }

    private fun programar(recordatorio: Recordatorio) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_RECORDATORIO,
            intentRecordatorio(context, recordatorio.turnoId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val momento = recordatorio.momento.toEpochMilli()
        if (context.puedeProgramarAlarmasExactas()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, momento, pendingIntent)
                return
            } catch (error: SecurityException) {
                // El permiso se revocó entre el chequeo y la llamada: se cae al inexacto.
                Timber.w(error, "Sin permiso de alarma exacta; se programa inexacta")
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, momento, pendingIntent)
    }

    private fun cancelar(turnoId: UUID) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_RECORDATORIO,
            intentRecordatorio(context, turnoId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private companion object {
        const val ARCHIVO_REGISTRO = "recordatorios_programados"
        const val CLAVE_IDS = "turno_ids"
        const val REQUEST_RECORDATORIO = 0
        const val REQUEST_TICK = 1
    }
}
