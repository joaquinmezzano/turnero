package com.turnero.app.domain.usecase

import app.cash.turbine.test
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeHorarioAtencionRepository
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.bloqueo
import com.turnero.app.testing.instanteDeTurno
import com.turnero.app.testing.turno
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Huecos del día. FECHA_BASE es lunes; el reloj arranca a las 07:00 de ese día para que
 * ninguna hora de la ventana esté en el pasado salvo que el test lo mueva.
 */
class ObtenerHuecosDisponiblesUseCaseTest {

    private val turnos = FakeTurnoRepository()
    private val bloqueos = FakeBloqueoRepository()
    private val horarios = FakeHorarioAtencionRepository()
    private val reloj = FakeClockProvider(instanteDeTurno(hora = 7))
    private val useCase = ObtenerHuecosDisponiblesUseCase(turnos, bloqueos, horarios, FakeZonaHorariaProvider(), reloj)

    private fun horas(vararg h: Int): List<LocalTime> = h.map { LocalTime.of(it, 0) }

    @Test
    fun `sin horario son las 15 horas de la ventana por defecto`() = runTest {
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())

        useCase(FECHA_BASE).test {
            assertEquals((8..22).map { LocalTime.of(it, 0) }, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `excluye las horas ocupadas por turnos y por bloqueos`() = runTest {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 14)
        turnos.emitirDelDia(listOf(turno(inicio = instanteDeTurno(hora = 9), duracionMin = 90)))
        bloqueos.emitirDelDia(
            listOf(bloqueo(inicio = instanteDeTurno(hora = 12), fin = instanteDeTurno(hora = 13))),
        )

        useCase(FECHA_BASE).test {
            // 09 y 10 por el turno de 90 min; 12 por el bloqueo.
            assertEquals(horas(11, 13), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `un turno cancelado no ocupa el hueco`() = runTest {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 11)
        turnos.emitirDelDia(
            listOf(turno(inicio = instanteDeTurno(hora = 9), estado = EstadoTurno.CANCELADO)),
        )
        bloqueos.emitirDelDia(emptyList())

        useCase(FECHA_BASE).test {
            assertEquals(horas(9, 10), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `excluye las horas que ya pasaron`() = runTest {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 14)
        reloj.instante = instanteDeTurno(hora = 11).plusSeconds(60)
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())

        useCase(FECHA_BASE).test {
            assertEquals(horas(12, 13), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `un dia cerrado no tiene huecos`() = runTest {
        horarios.cerrar(DayOfWeek.MONDAY)
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())

        useCase(FECHA_BASE).test {
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cambiar el horario re-emite los huecos`() = runTest {
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())

        useCase(FECHA_BASE).test {
            assertEquals(15, awaitItem().size)
            horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 11)
            assertEquals(horas(9, 10), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
