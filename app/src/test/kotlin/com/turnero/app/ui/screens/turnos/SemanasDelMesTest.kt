package com.turnero.app.ui.screens.turnos

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class SemanasDelMesTest {

    @Test
    fun `un mes que empieza en lunes no tiene relleno inicial`() {
        val semanas = semanasDelMes(YearMonth.of(2026, 6))

        assertEquals(5, semanas.size)
        assertEquals(LocalDate.of(2026, 6, 1), semanas.first().first())
        assertTrue(semanas.all { it.size == 7 })
    }

    @Test
    fun `un mes de 31 dias que empieza en domingo ocupa 6 filas`() {
        val semanas = semanasDelMes(YearMonth.of(2026, 3))

        assertEquals(6, semanas.size)
        assertEquals(LocalDate.of(2026, 2, 23), semanas.first().first())
        assertEquals(LocalDate.of(2026, 4, 5), semanas.last().last())
    }

    @Test
    fun `un febrero de 28 dias que empieza en lunes ocupa 4 filas`() {
        val semanas = semanasDelMes(YearMonth.of(2027, 2))

        assertEquals(4, semanas.size)
        assertEquals(LocalDate.of(2027, 2, 1), semanas.first().first())
        assertEquals(LocalDate.of(2027, 2, 28), semanas.last().last())
    }

    @Test
    fun `todas las semanas van de lunes a domingo`() {
        val semanas = semanasDelMes(YearMonth.of(2026, 12))

        assertTrue(semanas.all { it.first().dayOfWeek == DayOfWeek.MONDAY })
        assertTrue(semanas.all { it.last().dayOfWeek == DayOfWeek.SUNDAY })
    }

    @Test
    fun `con 15 horas disponibles los niveles coinciden con los umbrales del slice 5`() {
        assertEquals(NivelOcupacion.LIBRE, nivelOcupacion(0, 15))
        assertEquals(NivelOcupacion.BAJA, nivelOcupacion(1, 15))
        assertEquals(NivelOcupacion.BAJA, nivelOcupacion(5, 15))
        assertEquals(NivelOcupacion.MEDIA, nivelOcupacion(6, 15))
        assertEquals(NivelOcupacion.MEDIA, nivelOcupacion(10, 15))
        assertEquals(NivelOcupacion.LLENA, nivelOcupacion(11, 15))
        assertEquals(NivelOcupacion.LLENA, nivelOcupacion(15, 15))
    }

    @Test
    fun `los niveles son fracciones de las horas disponibles del dia`() {
        // Día de 6 horas: hasta 2 es baja, hasta 4 media, 5 o más llena.
        assertEquals(NivelOcupacion.BAJA, nivelOcupacion(2, 6))
        assertEquals(NivelOcupacion.MEDIA, nivelOcupacion(3, 6))
        assertEquals(NivelOcupacion.MEDIA, nivelOcupacion(4, 6))
        assertEquals(NivelOcupacion.LLENA, nivelOcupacion(5, 6))
    }

    @Test
    fun `sin horas disponibles el nivel es libre`() {
        assertEquals(NivelOcupacion.LIBRE, nivelOcupacion(0, 0))
        assertEquals(NivelOcupacion.LIBRE, nivelOcupacion(3, 0))
    }
}
