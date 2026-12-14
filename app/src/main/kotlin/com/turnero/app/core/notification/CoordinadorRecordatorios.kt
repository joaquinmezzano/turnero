package com.turnero.app.core.notification

import com.turnero.app.core.coroutines.AplicacionScope
import com.turnero.app.domain.recordatorio.SincronizarRecordatoriosUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mantiene los recordatorios reconciliados mientras vive el proceso.
 *
 * Colecciona [SincronizarRecordatoriosUseCase.continuo] en el scope de aplicación: cualquier
 * alta, edición, cambio de estado o baja de un turno, y cualquier cambio de anticipación,
 * vuelve a reconciliar sin que los use cases de escritura lo sepan.
 *
 * Un fallo se loguea y se reintenta unas pocas veces; nunca tumba la app. Si se agotan los
 * reintentos, el próximo arranque o el tick diario vuelven a sincronizar.
 */
@Singleton
class CoordinadorRecordatorios @Inject constructor(
    private val sincronizar: SincronizarRecordatoriosUseCase,
    private val alarmas: AlarmProgramadorRecordatorios,
    @AplicacionScope private val scope: CoroutineScope,
) {

    private var coleccion: Job? = null

    /** Se llama desde `TurneroApp.onCreate()`, después de crear los canales. Idempotente. */
    fun iniciar() {
        if (coleccion?.isActive == true) return
        coleccion = scope.launch {
            alarmas.programarTickDiario()
            sincronizar.continuo()
                .retryWhen { causa, intento ->
                    Timber.e(causa, "Falló la sincronización de recordatorios (intento %d)", intento + 1)
                    val reintentar = intento < MAX_REINTENTOS
                    if (reintentar) delay(ESPERA_BASE_MS * (intento + 1))
                    reintentar
                }
                .catch { Timber.e(it, "Sincronización de recordatorios detenida") }
                .collect()
        }
    }

    private companion object {
        const val MAX_REINTENTOS = 3L
        const val ESPERA_BASE_MS = 5_000L
    }
}
