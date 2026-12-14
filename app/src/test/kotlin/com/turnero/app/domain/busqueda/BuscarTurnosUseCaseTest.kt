package com.turnero.app.domain.busqueda

import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.instanteDeTurno
import com.turnero.app.testing.turno
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class BuscarTurnosUseCaseTest {

    private val turnos = FakeTurnoRepository()
    private val reloj = FakeClockProvider(instante = instanteDeTurno(hora = 12))
    private val buscar = BuscarTurnosUseCase(turnos, reloj, FakeZonaHorariaProvider())

    private val ana = UUID.randomUUID()
    private val beto = UUID.randomUUID()

    private fun conTurnos() {
        turnos.proyectarCliente(ana, "Pérez, Ana")
        turnos.proyectarCliente(beto, "Gómez, Beto")
        turnos.guardar(turno(clienteId = ana, inicio = instanteDeTurno(hora = 9), notas = "ana-pasado"))
        turnos.guardar(turno(clienteId = ana, inicio = instanteDeTurno(hora = 15), notas = "ana-futuro"))
        turnos.guardar(turno(clienteId = beto, inicio = instanteDeTurno(hora = 10), notas = "beto-pasado"))
        turnos.guardar(turno(clienteId = beto, inicio = instanteDeTurno(hora = 16), notas = "beto-futuro"))
    }

    private suspend fun notasDe(filtro: FiltroTurnos): List<String?> = buscar(filtro).first().map { it.turno.notas }

    @Test
    fun `por defecto trae los proximos en orden cronologico`() = runTest {
        conTurnos()

        assertEquals(listOf("ana-futuro", "beto-futuro"), notasDe(FiltroTurnos()))
    }

    @Test
    fun `pasados trae del mas reciente al mas viejo`() = runTest {
        conTurnos()

        assertEquals(listOf("beto-pasado", "ana-pasado"), notasDe(FiltroTurnos(periodo = PeriodoBusqueda.Pasados)))
    }

    @Test
    fun `el texto busca en el nombre del cliente sin acentos ni mayusculas`() = runTest {
        conTurnos()

        val filtro = FiltroTurnos(texto = "  PEREZ ", periodo = PeriodoBusqueda.Todos)

        assertEquals(listOf("ana-futuro", "ana-pasado"), notasDe(filtro))
    }

    @Test
    fun `sin estados elegidos pide todos al repositorio`() = runTest {
        buscar(FiltroTurnos()).first()

        assertEquals(EstadoTurno.entries.toSet(), turnos.ultimaBusqueda?.get(3))
    }

    @Test
    fun `los estados y el servicio elegidos llegan al repositorio`() = runTest {
        val servicioId = UUID.randomUUID()
        turnos.guardar(turno(servicioId = servicioId, inicio = instanteDeTurno(hora = 18), estado = EstadoTurno.CONFIRMADO, notas = "si"))
        turnos.guardar(turno(servicioId = servicioId, inicio = instanteDeTurno(hora = 19), notas = "no-estado"))
        turnos.guardar(turno(inicio = instanteDeTurno(hora = 20), estado = EstadoTurno.CONFIRMADO, notas = "no-servicio"))

        val filtro = FiltroTurnos(servicioId = servicioId, estados = setOf(EstadoTurno.CONFIRMADO))

        assertEquals(listOf("si"), notasDe(filtro))
    }

    @Test
    fun `el rango se pasa al repositorio como instantes de la zona`() = runTest {
        val dia = instanteDeTurno(hora = 0).atZone(FakeZonaHorariaProvider().zona()).toLocalDate()

        buscar(FiltroTurnos(periodo = PeriodoBusqueda.Rango(dia, dia))).first()

        val pedido = turnos.ultimaBusqueda!!
        assertEquals(instanteDeTurno(hora = 0), pedido[0])
        assertEquals(instanteDeTurno(hora = 0, dia = dia.dayOfMonth + 1), pedido[1])
    }
}
