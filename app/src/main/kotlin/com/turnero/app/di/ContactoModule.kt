package com.turnero.app.di

import com.turnero.app.data.preferencias.PreferenciasDataStore
import com.turnero.app.domain.contacto.PreferenciasContacto
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binding de `domain/contacto`: las preferencias comparten el `PreferenciasDataStore` singleton. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ContactoModule {

    @Binds
    abstract fun bindPreferenciasContacto(impl: PreferenciasDataStore): PreferenciasContacto
}
