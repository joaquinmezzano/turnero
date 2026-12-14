package com.turnero.app.domain.recordatorio

import app.cash.turbine.test
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakePreferenciasRecordatorio
import com.turnero.app.testing.FakeProgramadorRecordatorios
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.INICIO_BASE
import com.turnero.app.testing.turnoParaRecordatorio
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

class SincronizarRecordatoriosUseCaseTest {

    private val turnos = FakeTurnoRepository()
    private val preferencias = FakePreferenciasRecordatorio()
    private val programador = FakeProgramadorRecordatorios()
    private val reloj = FakeClockProvider(INICIO_BASE.minus(Duration.ofDays(1)))

    private val sincronizar = SincronizarRecordatoriosUseCase(
        turnos = turnos,
        preferencias = preferencias,
        programador = programador,
        calcular = CalcularRecordatoriosUseCase(),
        clock = reloj,
    )

    @Test
    fun `reconcilia los recordatorios deseados`() = runTest {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE)
        turnos.paraRecordatorios.value = listOf(turno)

        val resultado = sincronizar()

        assertTrue(resultado.isSuccess)
        assertEquals(
            listOf(turno.turnoId to INICIO_BASE.minus(Duration.ofHours(1))),
            programador.programados.map { it.turnoId to it.momento },
        )
    }

    @Test
    fun `la consulta arranca en ahora`() = runTest {
        sincronizar()

        assertEquals(reloj.instante, turnos.rangosRecordatorios.single().first)
    }

    @Test
    fun `sin turnos reconcilia con una lista vacia para cancelar todo`() = runTest {
        sincronizar()

        assertEquals(listOf(emptyList<Recordatorio>()), programador.reconciliaciones)
    }

    @Test
    fun `un fallo del programador se devuelve como failure`() = runTest {
        programador.fallo = IllegalStateException("AlarmManager")

        assertTrue(sincronizar().isFailure)
    }

    @Test
    fun `un cambio de anticipacion reprograma todo`() = runTest {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE)
        turnos.paraRecordatorios.value = listOf(turno)

        sincronizar.continuo().test {
            awaitItem()
            preferencias.guardarAnticipacion(Anticipacion.MINUTOS_15)
            awaitItem()
            preferencias.guardarAnticipacion(Anticipacion.SIN_RECORDATORIO)
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(
            listOf(
                listOf(INICIO_BASE.minus(Duration.ofHours(1))),
                listOf(INICIO_BASE.minus(Duration.ofMinutes(15))),
                emptyList(),
            ),
            programador.reconciliaciones.map { lista -> lista.map { it.momento } },
        )
    }

    @Test
    fun `un cambio en los turnos vuelve a reconciliar`() = runTest {
        val primero = turnoParaRecordatorio(inicio = INICIO_BASE)
        val segundo = turnoParaRecordatorio(inicio = INICIO_BASE.plus(Duration.ofHours(2)))
        turnos.paraRecordatorios.value = listOf(primero)

        sincronizar.continuo().test {
            awaitItem()
            turnos.paraRecordatorios.value = listOf(primero, segundo)
            awaitItem()
            turnos.paraRecordatorios.value = listOf(segundo)
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(
            listOf(listOf(primero.turnoId), listOf(primero.turnoId, segundo.turnoId), listOf(segundo.turnoId)),
            programador.reconciliaciones.map { lista -> lista.map { it.turnoId } },
        )
    }
}
