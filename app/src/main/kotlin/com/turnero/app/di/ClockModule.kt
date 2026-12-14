package com.turnero.app.di

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.SystemClockProvider
import com.turnero.app.core.datetime.SystemZonaHorariaProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * El `ClockProvider` es el unico punto del proyecto donde "ahora" se resuelve contra el
 * reloj real. Los tests de `domain` inyectan un fake y por eso son deterministas.
 *
 * Acá vive tambien la [ZonaHorariaProvider] por el mismo motivo: el turno se agenda a
 * partir de fecha y hora locales, y sin esa indireccion el test pasaria solo en la zona de
 * quien lo corre.
 *
 * Hasta el Slice 5 tambien se proveia acá la `VentanaAtencion` fija. Desde el Slice 6 la
 * ventana es la del dia, y los use cases la leen de `HorarioAtencionRepository`.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ClockModule {

    @Binds
    @Singleton
    abstract fun bindClockProvider(impl: SystemClockProvider): ClockProvider

    @Binds
    @Singleton
    abstract fun bindZonaHorariaProvider(impl: SystemZonaHorariaProvider): ZonaHorariaProvider
}