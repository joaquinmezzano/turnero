package com.turnero.app

import android.app.Application
import com.turnero.app.core.notification.CanalesNotificacion
import com.turnero.app.core.notification.CoordinadorRecordatorios
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class TurneroApp : Application() {

    @Inject
    lateinit var coordinadorRecordatorios: CoordinadorRecordatorios

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        // Los canales antes que cualquier recordatorio: una notificación en un canal
        // inexistente se descarta en silencio desde API 26.
        CanalesNotificacion.crear(this)
        coordinadorRecordatorios.iniciar()
    }
}
