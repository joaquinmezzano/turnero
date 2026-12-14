package com.turnero.app.testing

import com.turnero.app.domain.apariencia.Apariencia
import com.turnero.app.domain.apariencia.ModoTema
import com.turnero.app.domain.apariencia.PreferenciasApariencia
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Falso en memoria de [PreferenciasApariencia], con el mismo default que DataStore. */
class FakePreferenciasApariencia(inicial: Apariencia = Apariencia()) : PreferenciasApariencia {

    private val actual = MutableStateFlow(inicial)

    override val apariencia: Flow<Apariencia> = actual

    /** Fallo forzado de las escrituras. `null` = funcionan. */
    var falloGuardar: Throwable? = null

    val valor: Apariencia get() = actual.value

    override suspend fun guardarModoTema(modo: ModoTema) {
        falloGuardar?.let { throw it }
        actual.update { it.copy(modo = modo) }
    }

    override suspend fun guardarColorDinamico(activado: Boolean) {
        falloGuardar?.let { throw it }
        actual.update { it.copy(colorDinamico = activado) }
    }
}
