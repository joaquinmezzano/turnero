package com.turnero.app.domain.contacto

/**
 * Normalización de teléfonos escritos a mano ("+54 9 (11) 4321-1234").
 *
 * La ficha guarda el teléfono tal como lo escribió el profesional; acá se limpia solo al
 * contactar. No se valida contra un plan de numeración (eso sería libphonenumber y ~1 MB):
 * si el número está mal, la app de destino lo dice.
 */
object NumeroTelefono {

    private const val MINIMO_DIGITOS = 3

    /**
     * Número para marcar o mandar SMS: dígitos y un `+` inicial si lo había. `null` si no
     * quedan suficientes dígitos para ser un teléfono.
     */
    fun paraMarcar(telefono: String): String? {
        val digitos = telefono.filter(Char::isDigit)
        if (digitos.length < MINIMO_DIGITOS) return null
        return if (telefono.trim().startsWith("+")) "+$digitos" else digitos
    }

    /**
     * Número internacional sin `+` para `wa.me`.
     *
     * - `+54…` o `0054…` ya son internacionales: se quita el `+` o el `00`.
     * - Cualquier otro se toma como nacional: se le quitan los `0` de discado (el `0` de
     *   larga distancia) y se le antepone [prefijoPais].
     * - Sin prefijo configurado se usa como está: `wa.me` va a fallar con un número sin
     *   código de país y el profesional lo verá en WhatsApp.
     */
    fun paraWhatsApp(telefono: String, prefijoPais: String): String? {
        val marcable = paraMarcar(telefono) ?: return null
        return when {
            marcable.startsWith("+") -> marcable.drop(1)
            marcable.startsWith(DISCADO_INTERNACIONAL) -> marcable.removePrefix(DISCADO_INTERNACIONAL)
            prefijoPais.isEmpty() -> marcable
            else -> prefijoPais + marcable.trimStart('0')
        }
    }

    private const val DISCADO_INTERNACIONAL = "00"
}
