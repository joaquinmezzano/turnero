package com.turnero.app.domain.contacto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlantillaMensajeTest {

    private val datos = DatosMensaje(cliente = "Ana", servicio = "Corte", fecha = "lunes 14", hora = "10:00")

    @Test
    fun `reemplaza los cuatro marcadores`() {
        val mensaje = PlantillaMensaje.completar("Hola {cliente}: {servicio} el {fecha} a las {hora}.", datos)

        assertEquals("Hola Ana: Corte el lunes 14 a las 10:00.", mensaje)
    }

    @Test
    fun `un marcador repetido se reemplaza todas las veces`() {
        assertEquals("Ana, Ana", PlantillaMensaje.completar("{cliente}, {cliente}", datos))
    }

    @Test
    fun `un marcador desconocido queda tal cual para que el profesional lo vea`() {
        assertEquals("Hola {nombre}", PlantillaMensaje.completar("Hola {nombre}", datos))
    }
}
