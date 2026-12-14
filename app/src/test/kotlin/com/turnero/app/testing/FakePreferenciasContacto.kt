package com.turnero.app.testing

import com.turnero.app.domain.contacto.PreferenciasContacto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Falso en memoria de [PreferenciasContacto], con los mismos defaults que DataStore. */
class FakePreferenciasContacto(
    plantillaInicial: String? = null,
    prefijoInicial: String = "",
) : PreferenciasContacto {

    private val plantillaActual = MutableStateFlow(plantillaInicial)
    private val prefijoActual = MutableStateFlow(prefijoInicial)

    override val plantilla: Flow<String?> = plantillaActual
    override val prefijoPais: Flow<String> = prefijoActual

    /** Fallo forzado de las escrituras. `null` = funcionan. */
    var falloGuardar: Throwable? = null

    val plantillaGuardada: String? get() = plantillaActual.value
    val prefijoGuardado: String get() = prefijoActual.value

    override suspend fun guardarPlantilla(plantilla: String?) {
        falloGuardar?.let { throw it }
        plantillaActual.value = plantilla
    }

    override suspend fun guardarPrefijoPais(prefijo: String) {
        falloGuardar?.let { throw it }
        prefijoActual.value = prefijo
    }
}
