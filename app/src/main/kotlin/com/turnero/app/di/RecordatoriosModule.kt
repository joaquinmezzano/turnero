package com.turnero.app.di

import com.turnero.app.core.notification.AlarmProgramadorRecordatorios
import com.turnero.app.data.preferencias.PreferenciasDataStore
import com.turnero.app.domain.recordatorio.PreferenciasRecordatorio
import com.turnero.app.domain.recordatorio.ProgramadorRecordatorios
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Bindings de las interfaces de `domain/recordatorio`: el programador vive en
 * `core/notification` (Android) y las preferencias en `data/preferencias` (DataStore).
 * Las dos implementaciones ya son `@Singleton`.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RecordatoriosModule {

    @Binds
    abstract fun bindProgramadorRecordatorios(impl: AlarmProgramadorRecordatorios): ProgramadorRecordatorios

    @Binds
    abstract fun bindPreferenciasRecordatorio(impl: PreferenciasDataStore): PreferenciasRecordatorio
}
