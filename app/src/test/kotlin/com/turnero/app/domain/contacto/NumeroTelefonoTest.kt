package com.turnero.app.domain.contacto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class NumeroTelefonoTest {

    @Test
    fun `para marcar deja solo digitos y conserva el mas inicial`() {
        assertEquals("+5491143211234", NumeroTelefono.paraMarcar(" +54 9 (11) 4321-1234 "))
        assertEquals("01143211234", NumeroTelefono.paraMarcar("011 4321.1234"))
    }

    @Test
    fun `un telefono sin digitos suficientes no es marcable`() {
        assertNull(NumeroTelefono.paraMarcar("sin teléfono"))
        assertNull(NumeroTelefono.paraMarcar("12"))
    }

    @Test
    fun `whatsapp de un numero internacional quita el mas e ignora el prefijo`() {
        assertEquals("5491143211234", NumeroTelefono.paraWhatsApp("+54 9 11 4321-1234", prefijoPais = "34"))
    }

    @Test
    fun `whatsapp de un numero con 00 lo toma como internacional`() {
        assertEquals("34612345678", NumeroTelefono.paraWhatsApp("0034 612 345 678", prefijoPais = "549"))
    }

    @Test
    fun `whatsapp de un numero nacional antepone el prefijo y quita el cero de larga distancia`() {
        assertEquals("5491143211234", NumeroTelefono.paraWhatsApp("011 4321-1234", prefijoPais = "549"))
        assertEquals("5491143211234", NumeroTelefono.paraWhatsApp("11 4321-1234", prefijoPais = "549"))
    }

    @Test
    fun `whatsapp sin prefijo configurado usa el numero como esta`() {
        assertEquals("1143211234", NumeroTelefono.paraWhatsApp("11 4321-1234", prefijoPais = ""))
    }

    @Test
    fun `whatsapp de un telefono invalido es null`() {
        assertNull(NumeroTelefono.paraWhatsApp("--", prefijoPais = "549"))
    }
}
