package com.turnero.app.domain.apariencia

import com.turnero.app.core.result.capturandoErrores
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Apariencia vigente, para aplicar el tema en toda la app y para Ajustes. */
class ObtenerAparienciaUseCase @Inject constructor(
    private val preferencias: PreferenciasApariencia,
) {
    operator fun invoke(): Flow<Apariencia> = preferencias.apariencia
}

class GuardarModoTemaUseCase @Inject constructor(
    private val preferencias: PreferenciasApariencia,
) {
    suspend operator fun invoke(modo: ModoTema): Result<Unit> = capturandoErrores {
        preferencias.guardarModoTema(modo)
    }
}

class GuardarColorDinamicoUseCase @Inject constructor(
    private val preferencias: PreferenciasApariencia,
) {
    suspend operator fun invoke(activado: Boolean): Result<Unit> = capturandoErrores {
        preferencias.guardarColorDinamico(activado)
    }
}
