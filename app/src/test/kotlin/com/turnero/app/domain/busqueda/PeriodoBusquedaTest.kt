package com.turnero.app.domain.busqueda

import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.ZONA_BASE
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.LocalDate

class PeriodoBusquedaTest {

    @Test
    fun `proximos va desde ahora sin limite y en orden ascendente`() {
        assertEquals(VentanaBusqueda(INSTANTE_BASE, null), PeriodoBusqueda.Proximos.ventana(INSTANTE_BASE, ZONA_BASE))
        assertFalse(PeriodoBusqueda.Proximos.descendente)
    }

    @Test
    fun `pasados va hasta ahora y del mas reciente al mas viejo`() {
        assertEquals(VentanaBusqueda(null, INSTANTE_BASE), PeriodoBusqueda.Pasados.ventana(INSTANTE_BASE, ZONA_BASE))
        assertTrue(PeriodoBusqueda.Pasados.descendente)
    }

    @Test
    fun `todos no tiene limites`() {
        assertEquals(VentanaBusqueda(null, null), PeriodoBusqueda.Todos.ventana(INSTANTE_BASE, ZONA_BASE))
        assertTrue(PeriodoBusqueda.Todos.descendente)
    }

    @Test
    fun `un rango incluye los dos dias completos en la zona del telefono`() {
        val rango = PeriodoBusqueda.Rango(LocalDate.of(2026, 3, 16), LocalDate.of(2026, 3, 17))

        val ventana = rango.ventana(INSTANTE_BASE, ZONA_BASE)

        // Buenos Aires es UTC-3: la medianoche local son las 03:00 UTC.
        assertEquals(Instant.parse("2026-03-16T03:00:00Z"), ventana.desde)
        assertEquals(Instant.parse("2026-03-18T03:00:00Z"), ventana.hasta)
        assertFalse(rango.descendente)
    }

    @Test
    fun `un rango invertido no se puede construir`() {
        assertThrows<IllegalArgumentException> {
            PeriodoBusqueda.Rango(LocalDate.of(2026, 3, 17), LocalDate.of(2026, 3, 16))
        }
    }
}
