package com.turnero.app.core.intent

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/**
 * Intents para contactar al cliente sin backend: WhatsApp, SMS, llamada y email.
 *
 * Reciben números **ya normalizados** (`domain/contacto/NumeroTelefono`): acá no se decide
 * nada, solo se arma el `Intent`.
 *
 * - La llamada usa `ACTION_DIAL`, no `ACTION_CALL`: abre el marcador con el número cargado y
 *   no requiere el permiso `CALL_PHONE`. El profesional confirma con un toque.
 * - WhatsApp va por `https://wa.me/`: si WhatsApp no está instalado lo abre el navegador,
 *   que ofrece instalarlo o usar WhatsApp Web.
 */
object ContactIntents {

    fun whatsapp(numeroInternacional: String, mensaje: String?): Intent {
        val texto = mensaje?.takeIf { it.isNotBlank() }?.let { "?text=${Uri.encode(it)}" }.orEmpty()
        return Intent(Intent.ACTION_VIEW, "https://wa.me/$numeroInternacional$texto".toUri())
    }

    fun sms(numero: String, mensaje: String?): Intent =
        Intent(Intent.ACTION_SENDTO, "smsto:${Uri.encode(numero)}".toUri()).apply {
            if (!mensaje.isNullOrBlank()) putExtra(EXTRA_SMS_BODY, mensaje)
        }

    fun llamar(numero: String): Intent = Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(numero)}".toUri())

    fun email(direccion: String, asunto: String?, mensaje: String?): Intent =
        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(direccion))
            if (!asunto.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, asunto)
            if (!mensaje.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, mensaje)
        }

    /** Clave que leen las apps de SMS; no hay constante pública en el SDK. */
    private const val EXTRA_SMS_BODY = "sms_body"
}

/**
 * Lanza [intent] y devuelve `false` si no hay ninguna app que lo atienda (un dispositivo sin
 * telefonía no tiene marcador ni SMS). La pantalla muestra el aviso.
 */
fun Context.abrirContacto(intent: Intent): Boolean =
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
