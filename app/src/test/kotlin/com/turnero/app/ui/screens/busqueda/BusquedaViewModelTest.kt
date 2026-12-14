package com.turnero.app.ui.screens.busqueda

import com.turnero.app.R
import com.turnero.app.domain.busqueda.BuscarTurnosUseCase
import com.turnero.app.domain.busqueda.PeriodoBusqueda
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.domain.usecase.ObtenerServiciosUseCase
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeServicioRepository
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.MainDispatcherRule
import com.turnero.app.testing.instanteDeTurno
import com.turnero.app.testing.servicio
import com.turnero.app.testing.turno
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.util.UUID

/** El ViewModel se arma dentro de cada test, después de preparar los falsos (ver `ClienteDetalleViewModelTest`). */
@OptIn(ExperimentalCoroutinesApi::class)
class BusquedaViewModelTest {

    @RegisterExtension
    val mainDispatcherRule = MainDispatcherRule()

    private val turnos = FakeTurnoRepository()
    private val servicios = FakeServicioRepository()
    private val reloj = FakeClockProvider(instante = instanteDeTurno(hora = 12))

    private fun viewModel() = BusquedaViewModel(
        buscarTurnos = BuscarTurnosUseCase(turnos, reloj, FakeZonaHorariaProvider()),
        obtenerServicios = ObtenerServiciosUseCase(servicios),
    )

    private val ana = UUID.randomUUID()

    private fun conTurnos() {
        turnos.proyectarCliente(ana, "Pérez, Ana")
        turnos.guardar(turno(clienteId = ana, inicio = instanteDeTurno(hora = 9), notas = "pasado"))
        turnos.guardar(turno(clienteId = ana, inicio = instanteDeTurno(hora = 15), notas = "futuro"))
        turnos.guardar(turno(inicio = instanteDeTurno(hora = 16), estado = EstadoTurno.CANCELADO, notas = "otro"))
    }

    @Test
    fun `arranca cargando y muestra los proximos`() = runTest(mainDispatcherRule.testDispatcher) {
        conTurnos()
        val vm = viewModel()
        assertTrue(vm.uiState.value.cargando)

        advanceUntilIdle()

        assertFalse(vm.uiState.value.cargando)
        assertEquals(listOf("futuro", "otro"), vm.uiState.value.resultados.map { it.turno.notas })
        assertFalse(vm.uiState.value.filtrosActivos)
    }

    @Test
    fun `el texto se refleja al instante y filtra los resultados`() = runTest(mainDispatcherRule.testDispatcher) {
        conTurnos()
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarTexto("ana")
        assertEquals("ana", vm.uiState.value.filtro.texto)
        advanceUntilIdle()

        assertEquals(listOf("futuro"), vm.uiState.value.resultados.map { it.turno.notas })
        assertTrue(vm.uiState.value.filtrosActivos)
    }

    @Test
    fun `alternar un estado lo agrega y lo quita`() = runTest(mainDispatcherRule.testDispatcher) {
        conTurnos()
        val vm = viewModel()
        advanceUntilIdle()

        vm.alternarEstado(EstadoTurno.CANCELADO)
        advanceUntilIdle()
        assertEquals(listOf("otro"), vm.uiState.value.resultados.map { it.turno.notas })

        vm.alternarEstado(EstadoTurno.CANCELADO)
        advanceUntilIdle()
        assertEquals(emptySet<EstadoTurno>(), vm.uiState.value.filtro.estados)
        assertEquals(2, vm.uiState.value.resultados.size)
    }

    @Test
    fun `cambiar el periodo y limpiar vuelve a los proximos`() = runTest(mainDispatcherRule.testDispatcher) {
        conTurnos()
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarPeriodo(PeriodoBusqueda.Pasados)
        advanceUntilIdle()
        assertEquals(listOf("pasado"), vm.uiState.value.resultados.map { it.turno.notas })

        vm.limpiarFiltros()
        advanceUntilIdle()
        assertEquals(PeriodoBusqueda.Proximos, vm.uiState.value.filtro.periodo)
        assertEquals(2, vm.uiState.value.resultados.size)
    }

    @Test
    fun `los resultados se actualizan cuando cambian los turnos`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.resultados.isEmpty())

        turnos.guardar(turno(inicio = instanteDeTurno(hora = 18)))
        turnos.cambiosBusqueda.value += 1
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.resultados.size)
    }

    @Test
    fun `un fallo muestra el error y el siguiente cambio de filtro reintenta`() =
        runTest(mainDispatcherRule.testDispatcher) {
            conTurnos()
            turnos.falloBusqueda = IllegalStateException("base rota")
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(R.string.busqueda_error, vm.uiState.value.errorRes)

            turnos.falloBusqueda = null
            vm.cambiarPeriodo(PeriodoBusqueda.Todos)
            advanceUntilIdle()

            assertNull(vm.uiState.value.errorRes)
            assertEquals(3, vm.uiState.value.resultados.size)
        }

    @Test
    fun `el servicio elegido se muestra por su nombre`() = runTest(mainDispatcherRule.testDispatcher) {
        val corte = servicio(nombre = "Corte")
        servicios.guardar(corte)
        servicios.emitir(listOf(corte))
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarServicio(corte.id)

        assertEquals("Corte", vm.uiState.value.nombreServicioElegido)
    }
}
