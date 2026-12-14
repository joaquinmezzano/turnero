package com.turnero.app.domain.contacto

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** Plantilla y prefijo vigentes, juntos: Ajustes y las pantallas de contacto usan los dos. */
class ObtenerPreferenciasContactoUseCase @Inject constructor(
    private val preferencias: PreferenciasContacto,
) {
    operator fun invoke(): Flow<ConfiguracionContacto> =
        combine(preferencias.plantilla, preferencias.prefijoPais) { plantilla, prefijo ->
            ConfiguracionContacto(plantilla = plantilla, prefijoPais = prefijo)
        }
}

/** `plantilla == null` = usar la plantilla por defecto de `strings.xml`. */
data class ConfiguracionContacto(
    val plantilla: String?,
    val prefijoPais: String,
)
