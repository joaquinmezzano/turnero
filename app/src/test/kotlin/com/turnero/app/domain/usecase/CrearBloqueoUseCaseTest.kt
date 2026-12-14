package com.turnero.app.domain.usecase

import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.instanteDeTurno
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalTime

/**
 * Alta de bloqueos.
 *
 * La validacion que importa es la construccion del rango: la UI manda fecha y hora locales,
 * el use case las ancla con la zona inyectada y exige `fin > inicio`. El solapamiento no se
 * prueba aca porque vive en el repositorio, dentro de la transaccion de Room.
 */
class CrearBloqueoUseCaseTest {

    private val bloqueos = FakeBloqueoRepository()
    private val reloj = FakeClockProvider()
    private val zona = FakeZonaHorariaProvider()
    private val useCase = CrearBloqueoUseCase(bloqueos, reloj, zona)

    @Test
    fun `el alta devuelve el UUID del bloqueo persistido`() = runTest {
        val id = useCase(
            FECHA_BASE,
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(11, 0),
            motivo = null,
        ).getOrThrow()

        assertEquals(id, bloqueos.vivos().single().id)
    }

    @Test
    fun `el rango se ancla a la hora y a la zona inyectada`() = runTest {
        useCase(
            FECHA_BASE,
            LocalTime.of(10, 37),
            FECHA_BASE,
            LocalTime.of(12, 51),
            motivo = null,
        )

        val guardado = bloqueos.vivos().single()
        assertEquals(instanteDeTurno(hora = 10), guardado.inicio)
        assertEquals(instanteDeTurno(hora = 12), guardado.fin)
    }

    @Test
    fun `un bloqueo multi-dia conserva las fechas de cada extremo`() = runTest {
        useCase(
            FECHA_BASE,
            LocalTime.of(18, 0),
            FECHA_BASE.plusDays(2),
            LocalTime.of(9, 0),
            motivo = null,
        )

        val guardado = bloqueos.vivos().single()
        assertEquals(instanteDeTurno(hora = 18), guardado.inicio)
        assertEquals(instanteDeTurno(hora = 9, dia = 18), guardado.fin)
    }

    @Test
    fun `un bloqueo de un solo dia puede cruzar la medianoche`() = runTest {
        useCase(
            FECHA_BASE,
            LocalTime.of(22, 0),
            FECHA_BASE.plusDays(1),
            LocalTime.of(8, 0),
            motivo = null,
        )

        val guardado = bloqueos.vivos().single()
        assertEquals(instanteDeTurno(hora = 22), guardado.inicio)
        assertEquals(instanteDeTurno(hora = 8, dia = 17), guardado.fin)
    }

    @Test
    fun `el alta sella createdAt y updatedAt con el instante del reloj`() = runTest {
        useCase(
            FECHA_BASE,
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(11, 0),
            motivo = null,
        )

        val guardado = bloqueos.vivos().single()
        assertEquals(reloj.instante, guardado.createdAt)
        assertEquals(reloj.instante, guardado.updatedAt)
        assertNull(guardado.deletedAt)
    }

    @Test
    fun `el motivo se guarda recortado`() = runTest {
        useCase(
            FECHA_BASE,
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(11, 0),
            motivo = "  Feriado  ",
        )

        assertEquals("Feriado", bloqueos.vivos().single().motivo)
    }

    @Test
    fun `un motivo en blanco se guarda como null`() = runTest {
        useCase(
            FECHA_BASE,
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(11, 0),
            motivo = "   ",
        )

        assertNull(bloqueos.vivos().single().motivo)
    }

    @Test
    fun `un fin igual al inicio se rechaza con FinAntesDeInicio`() = runTest {
        val resultado = useCase(
            FECHA_BASE,
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(10, 0),
            motivo = null,
        )

        assertEquals(ErrorBloqueo.FinAntesDeInicio, resultado.exceptionOrNull())
        assertTrue(bloqueos.vivos().isEmpty())
        assertEquals(emptyList<String>(), bloqueos.llamadas, "no debe llegar al repositorio")
    }

    @Test
    fun `un fin anterior al inicio se rechaza con FinAntesDeInicio`() = runTest {
        val resultado = useCase(
            FECHA_BASE.plusDays(1),
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(11, 0),
            motivo = null,
        )

        assertEquals(ErrorBloqueo.FinAntesDeInicio, resultado.exceptionOrNull())
        assertTrue(bloqueos.vivos().isEmpty())
    }

    @Test
    fun `bloquear en el pasado es valido`() = runTest {
        reloj.instante = instanteDeTurno(hora = 20)

        val resultado = useCase(
            FECHA_BASE,
            LocalTime.of(9, 0),
            FECHA_BASE,
            LocalTime.of(10, 0),
            motivo = "Ausencia",
        )

        assertTrue(resultado.isSuccess)
        assertEquals(1, bloqueos.vivos().size)
    }

    @Test
    fun `el fallo del repositorio se propaga`() = runTest {
        val error = IllegalStateException("disco lleno")
        bloqueos.falloCrear = error

        val resultado = useCase(
            FECHA_BASE,
            LocalTime.of(10, 0),
            FECHA_BASE,
            LocalTime.of(11, 0),
            motivo = null,
        )

        assertEquals(error, resultado.exceptionOrNull())
    }
}
