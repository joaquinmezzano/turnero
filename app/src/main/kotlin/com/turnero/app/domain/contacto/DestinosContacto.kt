package com.turnero.app.domain.contacto

/**
 * A dónde se puede contactar a un cliente, ya normalizado. Cada destino es `null` cuando la
 * ficha no tiene el dato (o el teléfono no tiene suficientes dígitos): la pantalla esconde
 * el botón en vez de abrir una app que va a fallar.
 */
data class DestinosContacto(
    val telefono: String?,
    val whatsapp: String?,
    val email: String?,
) {
    val vacio: Boolean get() = telefono == null && whatsapp == null && email == null

    companion object {
        val NINGUNO = DestinosContacto(telefono = null, whatsapp = null, email = null)

        fun de(telefono: String?, email: String?, prefijoPais: String): DestinosContacto =
            DestinosContacto(
                telefono = telefono?.let(NumeroTelefono::paraMarcar),
                whatsapp = telefono?.let { NumeroTelefono.paraWhatsApp(it, prefijoPais) },
                email = email?.trim()?.takeIf { it.contains('@') },
            )
    }
}
