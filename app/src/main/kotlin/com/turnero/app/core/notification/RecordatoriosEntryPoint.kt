package com.turnero.app.core.notification

import com.turnero.app.core.coroutines.AplicacionScope
import com.turnero.app.domain.recordatorio.ObtenerTurnoARecordarUseCase
import com.turnero.app.domain.recordatorio.SincronizarRecordatoriosUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope

/**
 * Acceso a Hilt desde los `BroadcastReceiver`.
 *
 * Se usa un `EntryPoint` y no `@AndroidEntryPoint` porque `BroadcastReceiver.onReceive` es
 * abstracto: la inyección de Hilt depende de una llamada a `super.onReceive` que Kotlin no
 * permite escribir y que la transformación de bytecode tiene que insertar. El `EntryPoint`
 * no depende de esa magia.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface RecordatoriosEntryPoint {
    fun sincronizarRecordatorios(): SincronizarRecordatoriosUseCase
    fun obtenerTurnoARecordar(): ObtenerTurnoARecordarUseCase
    fun notificador(): NotificadorRecordatorio
    fun alarmas(): AlarmProgramadorRecordatorios

    @AplicacionScope
    fun aplicacionScope(): CoroutineScope
}
