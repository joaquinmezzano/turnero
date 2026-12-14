package com.turnero.app.domain.contacto

/** Errores de validación de las preferencias de contacto. */
sealed class ErrorContacto(message: String) : IllegalArgumentException(message) {
    class PlantillaDemasiadoLarga : ErrorContacto("La plantilla supera $LARGO_MAXIMO_PLANTILLA caracteres")
    class PrefijoInvalido : ErrorContacto("El prefijo debe tener solo dígitos, hasta $LARGO_MAXIMO_PREFIJO")
}

const val LARGO_MAXIMO_PLANTILLA = 500
const val LARGO_MAXIMO_PREFIJO = 4
