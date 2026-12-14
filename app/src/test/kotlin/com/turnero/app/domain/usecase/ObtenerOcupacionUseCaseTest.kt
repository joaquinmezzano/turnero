package com.turnero.app.domain.usecase

import app.cash.turbine.test
import com.turnero.app.domain.model.OcupacionDia
import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeHorarioAtencionRepository
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.ZONA_BASE
import com.turnero.app.testing.instanteDeTurno
import com.turnero.app.testing.turno
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Ocupación de un período: una consulta por tabla sobre el rango entero y el reparto por
 * día en `domain`.
 */
class ObtenerOcupacionUseCaseTest {

    private val turnos = FakeTurnoRepository()
    private val bloqueos = FakeBloqueoRepository()
    private val zona = FakeZonaHorariaProvider()
    private val horarios = FakeHorarioAtencionRepository()
    private val useCase = ObtenerOcupacionUseCase(turnos, bloqueos, horarios, zona)

    /** Lunes a domingo de la semana base. */
    private val domingo = FECHA_BASE.plusDays(6)

    @Test
    fun `el rango inclusivo se convierte a instantes con la zona inyectada`() = runTest {
        useCase(FECHA_BASE, domingo)

        val esperado = FECHA_BASE.atStartOfDay(ZONA_BASE).toInstant() to
            domingo.plusDays(1).atStartOfDay(ZONA_BASE).toInstant()
        assertEquals(esperado, turnos.rangos.single())
        assertEquals(esperado, bloqueos.rangos.single())
    }

    @Test
    fun `devuelve una entrada por fecha incluso para los dias vacios`() = runTest {
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())

        val resumen = useCase(FECHA_BASE, domingo).first()

        assertEquals((0L..6L).map { FECHA_BASE.plusDays(it) }, resumen.map { it.fecha })
        assertEquals(List(7) { OcupacionDia(FECHA_BASE.plusDays(it.toLong()), 0, 0, false, horasDisponibles = 15, cerrado = false) }, resumen)
    }

    @Test
    fun `reacciona a una nueva emision del repositorio`() = runTest {
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())

        useCase(FECHA_BASE, domingo).test {
            assertEquals(0, awaitItem().sumOf { it.turnos })

            turnos.emitirDelDia(
                listOf(turno(inicio = instanteDeTurno(hora = 10, dia = 18), duracionMin = 120)),
            )

            val actualizado = awaitItem()
            val miercoles = actualizado.single { it.fecha == FECHA_BASE.plusDays(2) }
            assertEquals(1, miercoles.turnos)
            assertEquals(2, miercoles.horasOcupadas)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
