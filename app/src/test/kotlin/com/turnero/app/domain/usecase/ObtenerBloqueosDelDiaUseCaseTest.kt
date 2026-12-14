package com.turnero.app.domain.usecase

import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.ZONA_BASE
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.ZoneId

/**
 * Lectura de bloqueos por dia: la conversion `LocalDate -> [00:00, 24:00)` tiene que usar la
 * zona inyectada, no la del telefono. Un dia en Madrid no empieza en el mismo `Instant` que
 * el mismo dia en Buenos Aires.
 */
class ObtenerBloqueosDelDiaUseCaseTest {

    private val bloqueos = FakeBloqueoRepository()
    private val zona = FakeZonaHorariaProvider()
    private val useCase = ObtenerBloqueosDelDiaUseCase(bloqueos, zona)

    @Test
    fun `el rango es el dia completo en la zona inyectada`() = runTest {
        useCase(FECHA_BASE)

        val (desde, hasta) = bloqueos.rangos.single()
        assertEquals(FECHA_BASE.atStartOfDay(ZONA_BASE).toInstant(), desde)
        assertEquals(FECHA_BASE.plusDays(1).atStartOfDay(ZONA_BASE).toInstant(), hasta)
    }

    @Test
    fun `el mismo dia en otra zona produce otro rango`() = runTest {
        useCase(FECHA_BASE)
        val enArgentina = bloqueos.rangos.single()

        zona.zona = ZoneId.of("Europe/Madrid")
        useCase(FECHA_BASE)
        val enMadrid = bloqueos.rangos.last()

        assertEquals(60L * 60L * 4L, enArgentina.first.epochSecond - enMadrid.first.epochSecond)
        assertEquals(60L * 60L * 4L, enArgentina.second.epochSecond - enMadrid.second.epochSecond)
    }

    @Test
    fun `el rango es semiabierto y no incluye al dia siguiente`() = runTest {
        useCase(FECHA_BASE)

        val (desde, hasta) = bloqueos.rangos.single()
        assertEquals(24L * 60L * 60L, hasta.epochSecond - desde.epochSecond)
    }
}
