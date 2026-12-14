package com.turnero.app.domain.usecase

import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.bloqueo
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Baja de bloqueos: siempre logica. La fila queda guardada con `deletedAt` y `updatedAt`, y
 * la segunda baja responde `NoExiste` en vez de tocar una fila ya liberada.
 */
class EliminarBloqueoUseCaseTest {

    private val bloqueos = FakeBloqueoRepository()
    private val reloj = FakeClockProvider()
    private val useCase = EliminarBloqueoUseCase(bloqueos, reloj)

    private val original = bloqueo()

    @Test
    fun `la baja marca deletedAt y updatedAt con el instante del reloj`() = runTest {
        bloqueos.guardar(original)
        reloj.instante = INSTANTE_BASE.plusSeconds(300)

        useCase(original.id).getOrThrow()

        val guardado = bloqueos.almacenado(original.id)
        assertEquals(reloj.instante, guardado.deletedAt)
        assertEquals(reloj.instante, guardado.updatedAt)
        assertTrue(bloqueos.vivos().isEmpty())
    }

    @Test
    fun `la baja no borra la fila`() = runTest {
        bloqueos.guardar(original)

        useCase(original.id).getOrThrow()

        assertEquals(original.id, bloqueos.almacenado(original.id).id)
    }

    @Test
    fun `un bloqueo inexistente devuelve NoExiste sin llamar a eliminar`() = runTest {
        val resultado = useCase(original.id)

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
        assertTrue(bloqueos.llamadas.none { it == "eliminar" })
    }

    @Test
    fun `una segunda baja devuelve NoExiste`() = runTest {
        bloqueos.guardar(original)
        useCase(original.id).getOrThrow()
        val momento = reloj.instante

        val resultado = useCase(original.id)

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
        assertEquals(momento, bloqueos.almacenado(original.id).deletedAt, "no debe volver a pisar deletedAt")
    }

    @Test
    fun `el fallo del repositorio se propaga`() = runTest {
        val error = IllegalStateException("base caida")
        bloqueos.guardar(original)
        bloqueos.falloEliminar = error

        val resultado = useCase(original.id)

        assertEquals(error, resultado.exceptionOrNull())
    }
}
