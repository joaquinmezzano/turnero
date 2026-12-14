package com.turnero.app.di

import com.turnero.app.core.coroutines.AplicacionScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import timber.log.Timber
import javax.inject.Singleton

/**
 * Scope de aplicación. `SupervisorJob`: el fallo de una tarea (un broadcast, la
 * sincronización) no cancela a las demás. El handler loguea lo que se escape en vez de
 * dejar que tumbe el proceso.
 */
@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {

    @Provides
    @Singleton
    @AplicacionScope
    fun provideAplicacionScope(): CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error ->
            Timber.e(error, "Error no capturado en el scope de aplicación")
        },
    )
}
