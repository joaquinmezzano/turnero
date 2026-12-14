package com.turnero.app.domain.recordatorio

import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.INICIO_BASE
import com.turnero.app.testing.turnoParaRecordatorio
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.UUID

class ObtenerTurnoARecordarUseCaseTest {

    private val turnos = FakeTurnoRepository()
    private val reloj = FakeClockProvider(INICIO_BASE.minus(Duration.ofHours(1)))
    private val obtener = ObtenerTurnoARecordarUseCase(turnos, reloj)

    @Test
    fun `un turno pendiente y futuro se recuerda con sus datos actuales`() = runTest {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE, clienteNombre = "Beto")
        turnos.paraRecordatorios.value = listOf(turno)

        assertEquals(turno, obtener(turno.turnoId).getOrThrow())
    }

    @Test
    fun `un turno cancelado no se recuerda`() = runTest {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE, estado = EstadoTurno.CANCELADO)
        turnos.paraRecordatorios.value = listOf(turno)

        assertNull(obtener(turno.turnoId).getOrThrow())
    }

    @Test
    fun `un turno que ya empezo no se recuerda`() = runTest {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE)
        turnos.paraRecordatorios.value = listOf(turno)
        reloj.instante = INICIO_BASE

        assertNull(obtener(turno.turnoId).getOrThrow())
    }

    @Test
    fun `un turno inexistente o liberado no se recuerda`() = runTest {
        assertNull(obtener(UUID.randomUUID()).getOrThrow())
    }

    @Test
    fun `un fallo de lectura se propaga`() = runTest {
        turnos.falloObtenerPorId = IllegalStateException("SQLite")

        assertTrue(obtener(UUID.randomUUID()).isFailure)
    }
}
