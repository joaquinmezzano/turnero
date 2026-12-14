package com.turnero.app.ui.theme

import com.turnero.app.domain.apariencia.Apariencia
import com.turnero.app.domain.apariencia.GuardarColorDinamicoUseCase
import com.turnero.app.domain.apariencia.GuardarModoTemaUseCase
import com.turnero.app.domain.apariencia.ModoTema
import com.turnero.app.domain.apariencia.ObtenerAparienciaUseCase
import com.turnero.app.testing.FakePreferenciasApariencia
import com.turnero.app.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class AparienciaViewModelTest {

    @RegisterExtension
    val mainDispatcherRule = MainDispatcherRule()

    private val preferencias = FakePreferenciasApariencia()

    private fun viewModel() = AparienciaViewModel(
        obtenerApariencia = ObtenerAparienciaUseCase(preferencias),
        guardarModoTema = GuardarModoTemaUseCase(preferencias),
        guardarColorDinamico = GuardarColorDinamicoUseCase(preferencias),
    )

    @Test
    fun `arranca con la apariencia por defecto guardada`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        assertEquals(Apariencia(ModoTema.SISTEMA, colorDinamico = true), vm.apariencia.value)
    }

    @Test
    fun `cambiar el modo lo guarda y lo refleja`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarModo(ModoTema.OSCURO)
        advanceUntilIdle()

        assertEquals(ModoTema.OSCURO, preferencias.valor.modo)
        assertEquals(ModoTema.OSCURO, vm.apariencia.value?.modo)
        assertFalse(vm.errorAlGuardar.value)
    }

    @Test
    fun `apagar el color dinamico lo guarda`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarColorDinamico(false)
        advanceUntilIdle()

        assertEquals(false, vm.apariencia.value?.colorDinamico)
    }

    @Test
    fun `si guardar falla se marca el error y no cambia la apariencia`() = runTest(mainDispatcherRule.testDispatcher) {
        preferencias.falloGuardar = IllegalStateException("disco lleno")
        val vm = viewModel()
        advanceUntilIdle()

        vm.cambiarModo(ModoTema.CLARO)
        advanceUntilIdle()

        assertTrue(vm.errorAlGuardar.value)
        assertEquals(ModoTema.SISTEMA, vm.apariencia.value?.modo)
    }
}
