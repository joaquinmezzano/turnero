package com.turnero.app.domain.usecase

import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.bloqueo
import com.turnero.app.testing.instanteDeTurno
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalTime

/**
 * Edicion de bloqueos: el rango se revalida y se reancla igual que en el alta, y la fila
 * conserva `id` y `createdAt` para que siga siendo la misma entidad.
 */
class ActualizarBloqueoUseCaseTest {

    private val bloqueos = FakeBloqueoRepository()
    private val reloj = FakeClockProvider()
    private val zona = FakeZonaHorariaProvider()
    private val useCase = ActualizarBloqueoUseCase(bloqueos, reloj, zona)

    private val original = bloqueo(motivo = "Feriado", createdAt = INSTANTE_BASE.minusSeconds(600))

    @Test
    fun `actualizar preserva id y createdAt y refresca updatedAt`() = runTest {
        bloqueos.guardar(original)
        reloj.instante = INSTANTE_BASE.plusSeconds(120)

        useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(14, 0),
            FECHA_BASE,
            LocalTime.of(16, 0),
            motivo = null,
        ).getOrThrow()

        val guardado = bloqueos.almacenado(original.id)
        assertEquals(original.id, guardado.id)
        assertEquals(original.createdAt, guardado.createdAt)
        assertEquals(reloj.instante, guardado.updatedAt)
        assertEquals(instanteDeTurno(hora = 14), guardado.inicio)
        assertEquals(instanteDeTurno(hora = 16), guardado.fin)
    }

    @Test
    fun `el motivo se recorta y se puede vaciar`() = runTest {
        bloqueos.guardar(original)

        useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(14, 0),
            FECHA_BASE,
            LocalTime.of(16, 0),
            motivo = "  ",
        ).getOrThrow()

        assertNull(bloqueos.almacenado(original.id).motivo)
    }

    @Test
    fun `un bloqueo que ya no existe devuelve NoExiste`() = runTest {
        val resultado = useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(14, 0),
            FECHA_BASE,
            LocalTime.of(16, 0),
            motivo = null,
        )

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
        assertTrue(bloqueos.llamadas.none { it == "actualizar" })
    }

    @Test
    fun `un bloqueo soft-deleted cuenta como inexistente`() = runTest {
        bloqueos.guardar(original.copy(deletedAt = INSTANTE_BASE))

        val resultado = useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(14, 0),
            FECHA_BASE,
            LocalTime.of(16, 0),
            motivo = null,
        )

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
    }

    @Test
    fun `un fin anterior al inicio se rechaza con FinAntesDeInicio y no escribe`() = runTest {
        bloqueos.guardar(original)

        val resultado = useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(16, 0),
            FECHA_BASE,
            LocalTime.of(14, 0),
            motivo = null,
        )

        assertEquals(ErrorBloqueo.FinAntesDeInicio, resultado.exceptionOrNull())
        assertEquals(original.inicio, bloqueos.almacenado(original.id).inicio)
        assertEquals(original.fin, bloqueos.almacenado(original.id).fin)
        assertTrue(bloqueos.llamadas.none { it == "actualizar" })
    }

    @Test
    fun `el fallo al leer se propaga sin intentar actualizar`() = runTest {
        val error = IllegalStateException("base caida")
        bloqueos.falloObtenerPorId = error

        val resultado = useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(14, 0),
            FECHA_BASE,
            LocalTime.of(16, 0),
            motivo = null,
        )

        assertEquals(error, resultado.exceptionOrNull())
        assertTrue(bloqueos.llamadas.none { it == "actualizar" })
    }

    @Test
    fun `el fallo al actualizar se propaga`() = runTest {
        val error = IllegalStateException("disk full")
        bloqueos.guardar(original)
        bloqueos.falloActualizar = error

        val resultado = useCase(
            original.id,
            FECHA_BASE,
            LocalTime.of(14, 0),
            FECHA_BASE,
            LocalTime.of(16, 0),
            motivo = null,
        )

        assertEquals(error, resultado.exceptionOrNull())
    }
}
