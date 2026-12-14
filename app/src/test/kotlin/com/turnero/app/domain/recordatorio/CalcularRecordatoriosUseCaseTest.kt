package com.turnero.app.domain.recordatorio

import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.testing.INICIO_BASE
import com.turnero.app.testing.turnoParaRecordatorio
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.time.Duration
import java.time.Instant

class CalcularRecordatoriosUseCaseTest {

    private val calcular = CalcularRecordatoriosUseCase()

    /** "Ahora" fijo: un día antes del turno base. */
    private val ahora: Instant = INICIO_BASE.minus(Duration.ofDays(1))

    @Test
    fun `el momento es el inicio menos la anticipacion`() {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE)

        val deseados = calcular(listOf(turno), Anticipacion.MINUTOS_30, ahora)

        assertEquals(1, deseados.size)
        assertEquals(INICIO_BASE.minus(Duration.ofMinutes(30)), deseados.single().momento)
        assertEquals(turno.turnoId, deseados.single().turnoId)
        assertEquals(INICIO_BASE, deseados.single().inicioTurno)
        assertEquals("Ana Pérez", deseados.single().clienteNombre)
        assertEquals("Corte", deseados.single().servicioNombre)
    }

    @Test
    fun `sin recordatorio devuelve una lista vacia`() {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE)

        assertTrue(calcular(listOf(turno), Anticipacion.SIN_RECORDATORIO, ahora).isEmpty())
    }

    @Test
    fun `un momento ya pasado se excluye aunque el turno sea futuro`() {
        // Turno en 30 minutos con anticipación de 1 hora: el aviso ya debería haber salido.
        val turno = turnoParaRecordatorio(inicio = ahora.plus(Duration.ofMinutes(30)))

        assertTrue(calcular(listOf(turno), Anticipacion.HORA_1, ahora).isEmpty())
    }

    @Test
    fun `un momento exactamente igual a ahora se excluye`() {
        val turno = turnoParaRecordatorio(inicio = ahora.plus(Duration.ofHours(1)))

        assertTrue(calcular(listOf(turno), Anticipacion.HORA_1, ahora).isEmpty())
    }

    @Test
    fun `un turno fuera del horizonte de 30 dias se excluye`() {
        val dentro = turnoParaRecordatorio(inicio = ahora.plus(Duration.ofDays(29)))
        val fuera = turnoParaRecordatorio(inicio = ahora.plus(Duration.ofDays(31)))

        val deseados = calcular(listOf(dentro, fuera), Anticipacion.HORA_1, ahora)

        assertEquals(listOf(dentro.turnoId), deseados.map { it.turnoId })
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTurno::class, names = ["ATENDIDO", "AUSENTE", "CANCELADO"])
    fun `los estados que no se recuerdan se excluyen`(estado: EstadoTurno) {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE, estado = estado)

        assertTrue(calcular(listOf(turno), Anticipacion.HORA_1, ahora).isEmpty())
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTurno::class, names = ["PENDIENTE", "CONFIRMADO"])
    fun `pendiente y confirmado se recuerdan`(estado: EstadoTurno) {
        val turno = turnoParaRecordatorio(inicio = INICIO_BASE, estado = estado)

        assertEquals(1, calcular(listOf(turno), Anticipacion.HORA_1, ahora).size)
    }

    @Test
    fun `los recordatorios salen ordenados por momento`() {
        val tarde = turnoParaRecordatorio(inicio = INICIO_BASE.plus(Duration.ofHours(3)))
        val temprano = turnoParaRecordatorio(inicio = INICIO_BASE)

        val deseados = calcular(listOf(tarde, temprano), Anticipacion.HORA_1, ahora)

        assertEquals(listOf(temprano.turnoId, tarde.turnoId), deseados.map { it.turnoId })
    }
}
