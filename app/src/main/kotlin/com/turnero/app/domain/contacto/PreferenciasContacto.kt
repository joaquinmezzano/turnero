package com.turnero.app.domain.contacto

import kotlinx.coroutines.flow.Flow

/**
 * Preferencias de contacto con el cliente. Lo declara `domain`, lo implementa `data` con
 * DataStore (el mismo archivo que las de recordatorios).
 */
interface PreferenciasContacto {

    /**
     * Plantilla del mensaje de WhatsApp/SMS. `null` = la plantilla por defecto, que vive en
     * `strings.xml` para poder traducirla: `domain` no conoce los recursos.
     */
    val plantilla: Flow<String?>

    /** Prefijo internacional (solo dígitos, p. ej. `549`) para teléfonos guardados sin `+`. */
    val prefijoPais: Flow<String>

    suspend fun guardarPlantilla(plantilla: String?)

    suspend fun guardarPrefijoPais(prefijo: String)
}
