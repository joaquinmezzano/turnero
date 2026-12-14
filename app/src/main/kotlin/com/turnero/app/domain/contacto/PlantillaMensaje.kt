package com.turnero.app.domain.contacto

/**
 * Rellena la plantilla del mensaje al cliente.
 *
 * Marcadores: `{cliente}`, `{servicio}`, `{fecha}` y `{hora}`. Los valores llegan ya
 * formateados: el formato de fecha y hora depende del locale y eso lo resuelve la UI.
 * Un marcador desconocido o mal escrito queda tal cual, para que el profesional lo vea en
 * el mensaje antes de enviarlo en vez de perder texto en silencio.
 */
object PlantillaMensaje {

    const val CLIENTE = "{cliente}"
    const val SERVICIO = "{servicio}"
    const val FECHA = "{fecha}"
    const val HORA = "{hora}"

    fun completar(plantilla: String, datos: DatosMensaje): String = plantilla
        .replace(CLIENTE, datos.cliente)
        .replace(SERVICIO, datos.servicio)
        .replace(FECHA, datos.fecha)
        .replace(HORA, datos.hora)
}

/** Valores ya formateados para [PlantillaMensaje.completar]. */
data class DatosMensaje(
    val cliente: String,
    val servicio: String,
    val fecha: String,
    val hora: String,
)
