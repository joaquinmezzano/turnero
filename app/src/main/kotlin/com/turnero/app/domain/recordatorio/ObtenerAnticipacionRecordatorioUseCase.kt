package com.turnero.app.domain.recordatorio

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Anticipación vigente de los recordatorios, para la pantalla de Ajustes. */
class ObtenerAnticipacionRecordatorioUseCase @Inject constructor(
    private val preferencias: PreferenciasRecordatorio,
) {
    operator fun invoke(): Flow<Anticipacion> = preferencias.anticipacion
}
