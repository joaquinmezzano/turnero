package com.turnero.app.domain.apariencia

import kotlinx.coroutines.flow.Flow

/** Preferencias de apariencia. Lo declara `domain`, lo implementa `data` con DataStore. */
interface PreferenciasApariencia {

    /** Apariencia vigente; emite de nuevo cada vez que cambia. Sin nada guardado, [Apariencia] por defecto. */
    val apariencia: Flow<Apariencia>

    suspend fun guardarModoTema(modo: ModoTema)

    suspend fun guardarColorDinamico(activado: Boolean)
}
