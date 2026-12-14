package com.turnero.app.domain.usecase

import com.turnero.app.domain.model.ErrorHorario
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeHorarioAtencionRepository
import com.turnero.app.testing.INSTANTE_BASE
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalTime

class GuardarHorarioAtencionUseCaseTest {

    private val horarios = FakeHorarioAtencionRepository()
    private val reloj = FakeClockProvider()
    private val useCase = GuardarHorarioAtencionUseCase(horarios, reloj)

    private suspend fun guardar(
        inicio: LocalTime = LocalTime.of(9, 0),
        fin: LocalTime = LocalTime.of(18, 0),
        abierto: Boolean = true,
        dia: DayOfWeek = DayOfWeek.MONDAY,
    ): Result<Unit> = useCase(dia, abierto, inicio, fin)

    // ------------------------------------------------------------------ validación

    @Test
    fun `un fin igual al inicio se rechaza con FinAntesDeInicio`() = runTest {
        val resultado = guardar(inicio = LocalTime.of(9, 0), fin = LocalTime.of(9, 0))

        assertEquals(ErrorHorario.FinAntesDeInicio, resultado.exceptionOrNull())
    }

    @Test
    fun `un fin anterior al inicio se rechaza con FinAntesDeInicio`() = runTest {
        val resultado = guardar(inicio = LocalTime.of(14, 0), fin = LocalTime.of(10, 0))

        assertEquals(ErrorHorario.FinAntesDeInicio, resultado.exceptionOrNull())
    }

    @Test
    fun `un inicio antes de las 6 se rechaza con FueraDeRango`() = runTest {
        val resultado = guardar(inicio = LocalTime.of(5, 0))

        assertEquals(ErrorHorario.FueraDeRango, resultado.exceptionOrNull())
    }

    @Test
    fun `un cierre despues de las 23 se rechaza con FueraDeRango`() = runTest {
        val resultado = guardar(fin = LocalTime.of(23, 30))

        assertEquals(ErrorHorario.FueraDeRango, resultado.exceptionOrNull())
    }

    @Test
    fun `una hora con minutos se rechaza con FueraDeRango`() = runTest {
        val resultado = guardar(inicio = LocalTime.of(9, 30))

        assertEquals(ErrorHorario.FueraDeRango, resultado.exceptionOrNull())
    }

    @Test
    fun `los extremos 06 a 23 son validos`() = runTest {
        assertTrue(guardar(inicio = LocalTime.of(6, 0), fin = LocalTime.of(23, 0)).isSuccess)
        assertTrue(guardar(inicio = LocalTime.of(22, 0), fin = LocalTime.of(23, 0)).isSuccess)
    }

    @Test
    fun `las horas se validan tambien con el dia cerrado`() = runTest {
        val resultado = guardar(abierto = false, inicio = LocalTime.of(12, 0), fin = LocalTime.of(10, 0))

        assertEquals(ErrorHorario.FinAntesDeInicio, resultado.exceptionOrNull())
    }

    @Test
    fun `una validacion fallida no llega al repositorio`() = runTest {
        guardar(inicio = LocalTime.of(5, 0))

        assertFalse("guardar" in horarios.llamadas)
    }

    // ------------------------------------------------------------------ upsert y timestamps

    @Test
    fun `el primer guardado de un dia inserta con los timestamps del reloj`() = runTest {
        guardar()

        val fila = requireNotNull(horarios.guardado(DayOfWeek.MONDAY))
        assertEquals(LocalTime.of(9, 0), fila.horaInicio)
        assertEquals(LocalTime.of(18, 0), fila.horaFin)
        assertTrue(fila.abierto)
        assertEquals(INSTANTE_BASE, fila.createdAt)
        assertEquals(INSTANTE_BASE, fila.updatedAt)
    }

    @Test
    fun `un segundo guardado del mismo dia actualiza y conserva id y createdAt`() = runTest {
        guardar()
        val original = requireNotNull(horarios.guardado(DayOfWeek.MONDAY))
        val masTarde = INSTANTE_BASE.plusSeconds(3600)
        reloj.instante = masTarde

        guardar(abierto = false, inicio = LocalTime.of(10, 0), fin = LocalTime.of(14, 0))

        val actualizado = requireNotNull(horarios.guardado(DayOfWeek.MONDAY))
        assertEquals(original.id, actualizado.id)
        assertEquals(original.createdAt, actualizado.createdAt)
        assertEquals(masTarde, actualizado.updatedAt)
        assertFalse(actualizado.abierto)
        assertEquals(LocalTime.of(10, 0), actualizado.horaInicio)
    }

    @Test
    fun `un fallo del repositorio vuelve como Result failure`() = runTest {
        val fallo = IllegalStateException("disco")
        horarios.falloGuardar = fallo

        assertEquals(fallo, guardar().exceptionOrNull())
    }
}
