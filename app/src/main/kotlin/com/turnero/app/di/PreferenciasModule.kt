package com.turnero.app.di

import com.turnero.app.data.preferencias.PreferenciasDataStore
import com.turnero.app.domain.apariencia.PreferenciasApariencia
import com.turnero.app.domain.contacto.PreferenciasContacto
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Bindings de las preferencias de `domain/contacto` y `domain/apariencia`: comparten el
 * `PreferenciasDataStore` singleton.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class PreferenciasModule {

    @Binds
    abstract fun bindPreferenciasContacto(impl: PreferenciasDataStore): PreferenciasContacto

    @Binds
    abstract fun bindPreferenciasApariencia(impl: PreferenciasDataStore): PreferenciasApariencia
}
