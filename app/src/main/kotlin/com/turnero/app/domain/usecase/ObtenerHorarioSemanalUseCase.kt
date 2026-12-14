package com.turnero.app.domain.usecase

import com.turnero.app.domain.model.HorarioSemanal
import com.turnero.app.domain.repository.HorarioAtencionRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Horario de atención de los 7 días, vivo. */
class ObtenerHorarioSemanalUseCase @Inject constructor(
    private val horarios: HorarioAtencionRepository,
) {
    operator fun invoke(): Flow<HorarioSemanal> = horarios.observarSemana()
}
