package com.turnero.app.domain.contacto

import com.turnero.app.core.result.capturandoErrores
import javax.inject.Inject

/**
 * Guarda la plantilla. Texto en blanco o `null` vuelve a la plantilla por defecto: un
 * mensaje vacío nunca es lo que se quiere mandar.
 */
class GuardarPlantillaMensajeUseCase @Inject constructor(
    private val preferencias: PreferenciasContacto,
) {
    suspend operator fun invoke(plantilla: String?): Result<Unit> {
        val limpia = plantilla?.trim()?.takeIf { it.isNotEmpty() }
        if (limpia != null && limpia.length > LARGO_MAXIMO_PLANTILLA) {
            return Result.failure(ErrorContacto.PlantillaDemasiadoLarga())
        }
        return capturandoErrores { preferencias.guardarPlantilla(limpia) }
    }
}
