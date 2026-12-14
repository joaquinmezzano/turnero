package com.turnero.app.domain.apariencia

/** Tema elegido por el profesional. [SISTEMA] sigue el modo oscuro del teléfono. */
enum class ModoTema { SISTEMA, CLARO, OSCURO }

/**
 * Preferencias visuales.
 *
 * @property colorDinamico usar la paleta del fondo de pantalla (Material You, Android 12+).
 *   En versiones anteriores se ignora y se usa la paleta propia de la app.
 */
data class Apariencia(
    val modo: ModoTema = ModoTema.SISTEMA,
    val colorDinamico: Boolean = true,
)
