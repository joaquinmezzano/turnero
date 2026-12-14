package com.turnero.app.domain.model

import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.ZONA_BASE
import com.turnero.app.testing.bloqueo
import com.turnero.app.testing.instanteDeTurno
import com.turnero.app.testing.turno
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Regla de ocupación compartida por la grilla del día y los resúmenes de semana y mes.
 *
 * Las filas se cuentan sobre la ventana `[08:00, 23:00)` de [VENTANA_POR_DEFECTO].
 */
class OcupacionDiaTest {

    private fun ocupacion(
        turnos: List<Turno> = emptyList(),
        bloqueos: List<Bloqueo> = emptyList(),
        fecha: java.time.LocalDate = FECHA_BASE,
    ): OcupacionDia = calcularOcupacion(listOf(fecha), turnos, bloqueos, ZONA_BASE, VENTANA_POR_DEFECTO).single()

    @Test
    fun `la ventana por defecto tiene 15 filas`() {
        assertEquals(15, VENTANA_POR_DEFECTO.totalFilas())
    }

    @Test
    fun `un turno de 2 horas ocupa 2 horas`() {
        val dia = ocupacion(turnos = listOf(turno(inicio = instanteDeTurno(hora = 10), duracionMin = 120)))

        assertEquals(1, dia.turnos)
        assertEquals(2, dia.horasOcupadas)
        assertEquals(
            setOf(2, 3),
            filasOcupadas(
                FECHA_BASE,
                listOf(turno(inicio = instanteDeTurno(hora = 10), duracionMin = 120)),
                emptyList(),
                ZONA_BASE,
                VENTANA_POR_DEFECTO,
            ),
        )
    }

    @Test
    fun `un turno de 90 minutos ocupa 2 horas como en la grilla`() {
        val dia = ocupacion(turnos = listOf(turno(inicio = instanteDeTurno(hora = 10), duracionMin = 90)))

        assertEquals(2, dia.horasOcupadas)
    }

    @Test
    fun `un turno cancelado o ausente no cuenta`() {
        val dia = ocupacion(
            turnos = listOf(
                turno(inicio = instanteDeTurno(hora = 10), duracionMin = 60, estado = EstadoTurno.CANCELADO),
                turno(inicio = instanteDeTurno(hora = 12), duracionMin = 60, estado = EstadoTurno.AUSENTE),
            ),
        )

        assertEquals(0, dia.turnos)
        assertEquals(0, dia.horasOcupadas)
    }

    @Test
    fun `un turno y un bloqueo en la misma hora cuentan una sola hora`() {
        val dia = ocupacion(
            turnos = listOf(turno(inicio = instanteDeTurno(hora = 10), duracionMin = 60)),
            bloqueos = listOf(bloqueo(inicio = instanteDeTurno(hora = 10), fin = instanteDeTurno(hora = 11))),
        )

        assertEquals(1, dia.horasOcupadas)
        assertTrue(dia.tieneBloqueo)
    }

    @Test
    fun `un bloqueo que cruza la medianoche se reparte entre los dos dias`() {
        val nocturno = bloqueo(
            inicio = instanteDeTurno(hora = 20),
            fin = instanteDeTurno(hora = 10, dia = FECHA_BASE.dayOfMonth + 1),
        )

        val dias = calcularOcupacion(
            listOf(FECHA_BASE, FECHA_BASE.plusDays(1)),
            emptyList(),
            listOf(nocturno),
            ZONA_BASE,
            VENTANA_POR_DEFECTO,
        )

        // 20, 21 y 22 el primer día; 08 y 09 el segundo.
        assertEquals(3, dias[0].horasOcupadas)
        assertEquals(2, dias[1].horasOcupadas)
        assertTrue(dias.all { it.tieneBloqueo })
    }

    @Test
    fun `un dia bloqueado entero ocupa las 15 horas`() {
        val dia = ocupacion(
            bloqueos = listOf(bloqueo(inicio = instanteDeTurno(hora = 8), fin = instanteDeTurno(hora = 23))),
        )

        assertEquals(15, dia.horasOcupadas)
    }

    @Test
    fun `un turno que termina pasadas las 23 se recorta a la ventana`() {
        val dias = calcularOcupacion(
            listOf(FECHA_BASE, FECHA_BASE.plusDays(1)),
            listOf(turno(inicio = instanteDeTurno(hora = 22), duracionMin = 180)),
            emptyList(),
            ZONA_BASE,
            VENTANA_POR_DEFECTO,
        )

        assertEquals(1, dias[0].horasOcupadas)
        assertEquals(0, dias[1].horasOcupadas)
        assertEquals(0, dias[1].turnos)
    }

    @Test
    fun `un bloqueo fuera de la ventana no marca tieneBloqueo`() {
        val dia = ocupacion(
            bloqueos = listOf(
                bloqueo(inicio = instanteDeTurno(hora = 6), fin = instanteDeTurno(hora = 8)),
                bloqueo(inicio = instanteDeTurno(hora = 23), fin = instanteDeTurno(hora = 0, dia = 17)),
            ),
        )

        assertEquals(0, dia.horasOcupadas)
        assertFalse(dia.tieneBloqueo)
    }

    @Test
    fun `solo cuenta los turnos que arrancan ese dia`() {
        val dias = calcularOcupacion(
            listOf(FECHA_BASE, FECHA_BASE.plusDays(1)),
            listOf(
                turno(inicio = instanteDeTurno(hora = 9)),
                turno(inicio = instanteDeTurno(hora = 9, dia = 17)),
                turno(inicio = instanteDeTurno(hora = 11, dia = 17)),
            ),
            emptyList(),
            ZONA_BASE,
            VENTANA_POR_DEFECTO,
        )

        assertEquals(listOf(1, 2), dias.map { it.turnos })
        assertEquals(listOf(1, 2), dias.map { it.horasOcupadas })
    }
}
