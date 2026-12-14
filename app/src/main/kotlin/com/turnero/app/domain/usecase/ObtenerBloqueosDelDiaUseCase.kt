package com.turnero.app.domain.usecase

import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.repository.BloqueoRepository
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/**
 * Bloqueos que se cruzan con un dia, ordenados por hora.
 *
 * Recibe un [LocalDate] y no un rango de `Instant` porque "el dia" es un concepto de la
 * agenda, no de la base: convertir la fecha local al intervalo `[00:00, 24:00)` de la zona
 * del telefono es regla de negocio. La query devuelve tambien los bloqueos que empezaron el
 * dia anterior o siguen al siguiente, porque un bloqueo multi-dia ocupa la agenda mientras
 * su rango se cruce con el dia visible.
 */
class ObtenerBloqueosDelDiaUseCase @Inject constructor(
    private val bloqueos: BloqueoRepository,
    private val zonaHoraria: ZonaHorariaProvider,
) {
    operator fun invoke(fecha: LocalDate): Flow<List<Bloqueo>> {
        val zona = zonaHoraria.zona()
        val desde: Instant = fecha.atStartOfDay(zona).toInstant()
        val hasta: Instant = fecha.plusDays(1).atStartOfDay(zona).toInstant()
        return bloqueos.observarEnRango(desde, hasta)
    }
}
