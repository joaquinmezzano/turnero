package com.turnero.app.domain.contacto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DestinosContactoTest {

    @Test
    fun `con telefono y email arma los tres destinos`() {
        val destinos = DestinosContacto.de("011 4321-1234", " ana@example.com ", prefijoPais = "549")

        assertEquals("01143211234", destinos.telefono)
        assertEquals("5491143211234", destinos.whatsapp)
        assertEquals("ana@example.com", destinos.email)
        assertFalse(destinos.vacio)
    }

    @Test
    fun `sin datos de contacto no hay destinos`() {
        assertTrue(DestinosContacto.de(telefono = null, email = null, prefijoPais = "549").vacio)
    }

    @Test
    fun `un email sin arroba no es un destino`() {
        assertNull(DestinosContacto.de(telefono = null, email = "ana", prefijoPais = "").email)
    }
}
