package com.turnero.app.ui.screens.horarios

import com.turnero.app.R
import com.turnero.app.domain.usecase.GuardarHorarioAtencionUseCase
import com.turnero.app.domain.usecase.ObtenerHorarioSemanalUseCase
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeHorarioAtencionRepository
import com.turnero.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class HorariosViewModelTest {

    @RegisterExtension
    val mainDispatcherRule = MainDispatcherRule()

    private val horarios = FakeHorarioAtencionRepository()
    private val reloj = FakeClockProvider()

    private fun viewModel() = HorariosViewModel(
        obtenerHorarioSemanal = ObtenerHorarioSemanalUseCase(horarios),
        guardarHorario = GuardarHorarioAtencionUseCase(horarios, reloj),
    )

    @Test
    fun `carga los 7 dias de lunes a domingo`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        val estado = vm.uiState.value
        assertFalse(estado.cargando)
        assertEquals(DayOfWeek.entries, estado.dias.map { it.dia })
    }

    @Test
    fun `un dia sin fila se muestra abierto de 08 a 23`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        val lunes = vm.uiState.value.dias.first()
        assertTrue(lunes.abierto)
        assertEquals(LocalTime.of(8, 0), lunes.horaInicio)
        assertEquals(LocalTime.of(23, 0), lunes.horaFin)
    }

    @Test
    fun `un dia guardado se muestra con sus valores`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.cerrar(DayOfWeek.SUNDAY)
        horarios.abrir(DayOfWeek.SATURDAY, desde = 9, hasta = 13)
        val vm = viewModel()
        advanceUntilIdle()

        val porDia = vm.uiState.value.dias.associateBy { it.dia }
        assertFalse(porDia.getValue(DayOfWeek.SUNDAY).abierto)
        assertEquals(LocalTime.of(13, 0), porDia.getValue(DayOfWeek.SATURDAY).horaFin)
    }

    @Test
    fun `cambiar el inicio de una fila lo guarda y la fila se refresca`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarInicio(DayOfWeek.MONDAY, LocalTime.of(10, 0))
            advanceUntilIdle()

            assertEquals(LocalTime.of(10, 0), horarios.guardado(DayOfWeek.MONDAY)?.horaInicio)
            assertEquals(LocalTime.of(10, 0), vm.uiState.value.dias.first().horaInicio)
            // El resto del horario del día no cambia.
            assertEquals(LocalTime.of(23, 0), horarios.guardado(DayOfWeek.MONDAY)?.horaFin)
        }

    @Test
    fun `cerrar un dia lo guarda cerrado`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarAbierto(DayOfWeek.WEDNESDAY, false)
        advanceUntilIdle()

        assertEquals(false, horarios.guardado(DayOfWeek.WEDNESDAY)?.abierto)
    }

    @Test
    fun `un guardado invalido deja el error inline en esa fila y la revierte`() =
        runTest(mainDispatcherRule.testDispatcher) {
            horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 12)
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarFin(DayOfWeek.MONDAY, LocalTime.of(8, 0))
            advanceUntilIdle()

            val estado = vm.uiState.value
            assertEquals(R.string.error_horario_fin_antes_de_inicio, estado.errores[DayOfWeek.MONDAY])
            assertNull(estado.errores[DayOfWeek.TUESDAY])
            // La fila vuelve a lo guardado, no queda el valor optimista que falló.
            assertEquals(LocalTime.of(12, 0), estado.dias.first().horaFin)
        }

    @Test
    fun `un guardado correcto limpia el error de la fila`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 12)
        val vm = viewModel()
        advanceUntilIdle()
        vm.cambiarFin(DayOfWeek.MONDAY, LocalTime.of(8, 0))
        advanceUntilIdle()

        vm.cambiarFin(DayOfWeek.MONDAY, LocalTime.of(13, 0))
        advanceUntilIdle()

        assertNull(vm.uiState.value.errores[DayOfWeek.MONDAY])
    }

    @Test
    fun `abrir despues del cierre corre el cierre una hora despues`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 12)
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarInicio(DayOfWeek.MONDAY, LocalTime.of(14, 0))
        advanceUntilIdle()

        val lunes = vm.uiState.value.dias.first()
        assertNull(vm.uiState.value.errores[DayOfWeek.MONDAY])
        assertEquals(LocalTime.of(14, 0), lunes.horaInicio)
        assertEquals(LocalTime.of(15, 0), lunes.horaFin)
    }

    @Test
    fun `dos cambios seguidos del mismo dia no se pisan`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 12)
        val vm = viewModel()
        advanceUntilIdle()

        // Sin `advanceUntilIdle` en el medio: el segundo cambio parte del primero, no de la
        // última emisión de Room.
        vm.cambiarInicio(DayOfWeek.MONDAY, LocalTime.of(10, 0))
        vm.cambiarFin(DayOfWeek.MONDAY, LocalTime.of(18, 0))
        advanceUntilIdle()

        val lunes = vm.uiState.value.dias.first()
        assertEquals(LocalTime.of(10, 0), lunes.horaInicio)
        assertEquals(LocalTime.of(18, 0), lunes.horaFin)
    }

    @Test
    fun `un fallo del repositorio se muestra como error generico`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.falloGuardar = IllegalStateException("disco")
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarAbierto(DayOfWeek.MONDAY, false)
        advanceUntilIdle()

        assertEquals(R.string.error_generico, vm.uiState.value.errores[DayOfWeek.MONDAY])
    }
}
