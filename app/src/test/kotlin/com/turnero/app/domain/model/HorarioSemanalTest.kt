package com.turnero.app.domain.model

import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.horario
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalTime

class HorarioSemanalTest {

    @Test
    fun `un dia sin fila usa la ventana por defecto`() {
        val semana = HorarioSemanal.desde(emptyList())

        DayOfWeek.entries.forEach { assertEquals(VENTANA_POR_DEFECTO, semana.ventana(it)) }
    }

    @Test
    fun `la ventana por defecto equivale a un horario de 08 a 23`() {
        assertEquals(VENTANA_POR_DEFECTO, horario(DayOfWeek.MONDAY, desde = 8, hasta = 23).ventana())
    }

    @Test
    fun `un dia cerrado no tiene ventana`() {
        val semana = HorarioSemanal.desde(listOf(horario(DayOfWeek.SUNDAY, abierto = false)))

        assertNull(semana.ventana(DayOfWeek.SUNDAY))
        assertEquals(VENTANA_POR_DEFECTO, semana.ventana(DayOfWeek.SATURDAY))
    }

    @Test
    fun `el cierre exclusivo se convierte en la ultima hora de inicio inclusiva`() {
        val semana = HorarioSemanal.desde(listOf(horario(DayOfWeek.MONDAY, desde = 9, hasta = 18)))

        assertEquals(
            VentanaAtencion(desde = LocalTime.of(9, 0), hasta = LocalTime.of(17, 0)),
            semana.ventana(DayOfWeek.MONDAY),
        )
    }

    @Test
    fun `un horario de una sola hora admite un unico inicio`() {
        val ventana = requireNotNull(horario(DayOfWeek.MONDAY, desde = 22, hasta = 23).ventana())

        assertEquals(1, ventana.totalFilas())
    }

    @Test
    fun `una fila con deletedAt se ignora`() {
        val borrado = horario(DayOfWeek.MONDAY, abierto = false).copy(deletedAt = INSTANTE_BASE)

        assertEquals(VENTANA_POR_DEFECTO, HorarioSemanal.desde(listOf(borrado)).ventana(DayOfWeek.MONDAY))
    }

    @Test
    fun `el horario guardado de un dia cerrado conserva sus horas`() {
        val semana = HorarioSemanal.desde(listOf(horario(DayOfWeek.MONDAY, abierto = false, desde = 10, hasta = 14)))

        assertEquals(LocalTime.of(10, 0), semana.horario(DayOfWeek.MONDAY)?.horaInicio)
        assertNull(semana.horario(DayOfWeek.TUESDAY))
    }
}
