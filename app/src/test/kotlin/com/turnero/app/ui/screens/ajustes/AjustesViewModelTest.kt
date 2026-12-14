package com.turnero.app.ui.screens.ajustes

import com.turnero.app.R
import com.turnero.app.domain.contacto.GuardarPlantillaMensajeUseCase
import com.turnero.app.domain.contacto.GuardarPrefijoPaisUseCase
import com.turnero.app.domain.contacto.LARGO_MAXIMO_PLANTILLA
import com.turnero.app.domain.contacto.ObtenerPreferenciasContactoUseCase
import com.turnero.app.domain.recordatorio.Anticipacion
import com.turnero.app.domain.recordatorio.GuardarAnticipacionRecordatorioUseCase
import com.turnero.app.domain.recordatorio.ObtenerAnticipacionRecordatorioUseCase
import com.turnero.app.testing.FakePreferenciasContacto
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
    private val contacto = FakePreferenciasContacto()

    private fun viewModel() = AjustesViewModel(
        obtenerAnticipacion = ObtenerAnticipacionRecordatorioUseCase(preferencias),
        guardarAnticipacion = GuardarAnticipacionRecordatorioUseCase(preferencias),
        obtenerPreferenciasContacto = ObtenerPreferenciasContactoUseCase(contacto),
        guardarPlantillaMensaje = GuardarPlantillaMensajeUseCase(contacto),
        guardarPrefijoPais = GuardarPrefijoPaisUseCase(contacto),
    )

    // ------------------------------------------------------------ mensajes al cliente

    @Test
    fun `sin plantilla propia la plantilla guardada es null y no hay borrador`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            assertNull(vm.uiState.value.plantillaGuardada)
            assertFalse(vm.uiState.value.plantillaModificada)
            assertFalse(vm.uiState.value.usaPlantillaPropia)
        }

    @Test
    fun `editar y guardar la plantilla la persiste y descarta el borrador`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.editarPlantilla("Hola {cliente}")
            assertTrue(vm.uiState.value.plantillaModificada)
            vm.guardarPlantilla()
            advanceUntilIdle()

            assertEquals("Hola {cliente}", contacto.plantillaGuardada)
            assertEquals("Hola {cliente}", vm.uiState.value.plantillaGuardada)
            assertNull(vm.uiState.value.borradorPlantilla)
            assertTrue(vm.uiState.value.usaPlantillaPropia)
        }

    @Test
    fun `restaurar vuelve a la plantilla por defecto`() =
        runTest(mainDispatcherRule.testDispatcher) {
            contacto.guardarPlantilla("Propia")
            val vm = viewModel()
            advanceUntilIdle()

            vm.restaurarPlantilla()
            advanceUntilIdle()

            assertNull(contacto.plantillaGuardada)
            assertNull(vm.uiState.value.plantillaGuardada)
        }

    @Test
    fun `una plantilla demasiado larga muestra el error y conserva el borrador`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            val larga = "x".repeat(LARGO_MAXIMO_PLANTILLA + 1)

            vm.editarPlantilla(larga)
            vm.guardarPlantilla()
            advanceUntilIdle()

            assertEquals(R.string.ajustes_error_plantilla_larga, vm.uiState.value.errorContactoRes)
            assertEquals(larga, vm.uiState.value.borradorPlantilla)
            assertNull(contacto.plantillaGuardada)
        }

    @Test
    fun `guardar el prefijo lo normaliza`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.editarPrefijo("+54 9")
            assertTrue(vm.uiState.value.prefijoModificado)
            vm.guardarPrefijo()
            advanceUntilIdle()

            assertEquals("549", contacto.prefijoGuardado)
            assertEquals("549", vm.uiState.value.prefijoPais)
            assertFalse(vm.uiState.value.prefijoModificado)
        }

    @Test
    fun `un prefijo invalido muestra el error`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()

            vm.editarPrefijo("abc")
            vm.guardarPrefijo()
            advanceUntilIdle()

            assertEquals(R.string.ajustes_error_prefijo, vm.uiState.value.errorContactoRes)
            assertEquals("", contacto.prefijoGuardado)
        }

    @Test
    fun `editar despues de un error lo limpia`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.editarPrefijo("abc")
            vm.guardarPrefijo()
            advanceUntilIdle()

            vm.editarPrefijo("54")

            assertNull(vm.uiState.value.errorContactoRes)
        }

    // ------------------------------------------------------------ recordatorios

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
