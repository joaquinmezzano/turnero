package com.turnero.app.domain.contacto

import app.cash.turbine.test
import com.turnero.app.testing.FakePreferenciasContacto
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PreferenciasContactoUseCasesTest {

    private val preferencias = FakePreferenciasContacto()
    private val guardarPlantilla = GuardarPlantillaMensajeUseCase(preferencias)
    private val guardarPrefijo = GuardarPrefijoPaisUseCase(preferencias)

    @Test
    fun `obtener combina plantilla y prefijo`() = runTest {
        ObtenerPreferenciasContactoUseCase(preferencias)().test {
            assertEquals(ConfiguracionContacto(plantilla = null, prefijoPais = ""), awaitItem())
            preferencias.guardarPrefijoPais("549")
            assertEquals(ConfiguracionContacto(plantilla = null, prefijoPais = "549"), awaitItem())
        }
    }

    @Test
    fun `guarda la plantilla sin espacios sobrantes`() = runTest {
        assertTrue(guardarPlantilla("  Hola {cliente}  ").isSuccess)

        assertEquals("Hola {cliente}", preferencias.plantillaGuardada)
    }

    @Test
    fun `una plantilla en blanco vuelve a la plantilla por defecto`() = runTest {
        preferencias.guardarPlantilla("Hola")

        guardarPlantilla("   ")

        assertNull(preferencias.plantillaGuardada)
    }

    @Test
    fun `rechaza una plantilla demasiado larga`() = runTest {
        val resultado = guardarPlantilla("x".repeat(LARGO_MAXIMO_PLANTILLA + 1))

        assertInstanceOf(ErrorContacto.PlantillaDemasiadoLarga::class.java, resultado.exceptionOrNull())
        assertNull(preferencias.plantillaGuardada)
    }

    @Test
    fun `el prefijo acepta mas y espacios y guarda solo digitos`() = runTest {
        assertTrue(guardarPrefijo("+54 9").isSuccess)

        assertEquals("549", preferencias.prefijoGuardado)
    }

    @Test
    fun `un prefijo vacio lo borra`() = runTest {
        preferencias.guardarPrefijoPais("549")

        assertTrue(guardarPrefijo("").isSuccess)

        assertEquals("", preferencias.prefijoGuardado)
    }

    @Test
    fun `rechaza un prefijo con letras o demasiado largo`() = runTest {
        assertInstanceOf(ErrorContacto.PrefijoInvalido::class.java, guardarPrefijo("54a").exceptionOrNull())
        assertInstanceOf(ErrorContacto.PrefijoInvalido::class.java, guardarPrefijo("12345").exceptionOrNull())
        assertEquals("", preferencias.prefijoGuardado)
    }

    @Test
    fun `un fallo de escritura se devuelve como failure`() = runTest {
        preferencias.falloGuardar = IllegalStateException("disco lleno")

        assertTrue(guardarPlantilla("Hola").isFailure)
        assertTrue(guardarPrefijo("54").isFailure)
    }
}
