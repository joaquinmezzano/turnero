package com.turnero.app.ui.screens.ajustes

import com.turnero.app.R
import com.turnero.app.domain.recordatorio.Anticipacion
import com.turnero.app.domain.recordatorio.GuardarAnticipacionRecordatorioUseCase
import com.turnero.app.domain.recordatorio.ObtenerAnticipacionRecordatorioUseCase
import com.turnero.app.testing.FakePreferenciasRecordatorio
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

@OptIn(ExperimentalCoroutinesApi::class)
class AjustesViewModelTest {

    @RegisterExtension
    val mainDispatcherRule = MainDispatcherRule()

    private val preferencias = FakePreferenciasRecordatorio()

    private fun viewModel() = AjustesViewModel(
        obtenerAnticipacion = ObtenerAnticipacionRecordatorioUseCase(preferencias),
        guardarAnticipacion = GuardarAnticipacionRecordatorioUseCase(preferencias),
    )

    @Test
    fun `arranca cargando y despues muestra la anticipacion guardada`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            assertTrue(vm.uiState.value.cargando)

            advanceUntilIdle()

            assertFalse(vm.uiState.value.cargando)
            assertEquals(Anticipacion.HORA_1, vm.uiState.value.anticipacion)
        }

    @Test
    fun `ofrece las cinco opciones`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(Anticipacion.entries, vm.uiState.value.opciones)
    }

    @Test
    fun `cambiar la anticipacion la guarda y la pantalla se refresca`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarAnticipacion(Anticipacion.MINUTOS_30)
            advanceUntilIdle()

            assertEquals(Anticipacion.MINUTOS_30, preferencias.valor)
            assertEquals(Anticipacion.MINUTOS_30, vm.uiState.value.anticipacion)
            assertNull(vm.uiState.value.errorRes)
        }

    @Test
    fun `si guardar falla se muestra el error y no cambia la anticipacion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            preferencias.falloGuardar = IllegalStateException("disco lleno")
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarAnticipacion(Anticipacion.HORAS_2)
            advanceUntilIdle()

            assertEquals(R.string.ajustes_error_guardar, vm.uiState.value.errorRes)
            assertEquals(Anticipacion.HORA_1, vm.uiState.value.anticipacion)
        }

    @Test
    fun `los permisos informados por la pantalla quedan en el estado`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.actualizarPermisos(notificaciones = false, alarmasExactas = true)

            assertFalse(vm.uiState.value.notificacionesPermitidas)
            assertTrue(vm.uiState.value.alarmasExactasPermitidas)
        }
}
