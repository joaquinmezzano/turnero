package com.turnero.app.domain.contacto

import com.turnero.app.core.result.capturandoErrores
import javax.inject.Inject

/**
 * Guarda el prefijo internacional. Acepta `+54 9` y lo guarda como `549`; vacío lo borra.
 */
class GuardarPrefijoPaisUseCase @Inject constructor(
    private val preferencias: PreferenciasContacto,
) {
    suspend operator fun invoke(prefijo: String): Result<Unit> {
        val sinAdornos = prefijo.filterNot { it.isWhitespace() || it == '+' || it == '-' }
        if (sinAdornos.length > LARGO_MAXIMO_PREFIJO || !sinAdornos.all(Char::isDigit)) {
            return Result.failure(ErrorContacto.PrefijoInvalido())
        }
        return capturandoErrores { preferencias.guardarPrefijoPais(sinAdornos) }
    }
}
