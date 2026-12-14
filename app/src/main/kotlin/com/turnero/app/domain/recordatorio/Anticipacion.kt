package com.turnero.app.domain.recordatorio

/**
 * Cuánto antes del turno llega el recordatorio. Es una preferencia global (no por turno).
 *
 * [minutos] es `null` para [SIN_RECORDATORIO]: "no avisar" no es "avisar con 0 minutos".
 * Se persiste por [minutos] y no por nombre de constante, para que renombrar una constante
 * no invalide lo guardado.
 */
enum class Anticipacion(val minutos: Long?) {
    SIN_RECORDATORIO(null),
    MINUTOS_15(15),
    MINUTOS_30(30),
    HORA_1(60),
    HORAS_2(120),
    ;

    companion object {
        val POR_DEFECTO: Anticipacion = HORA_1

        /** Lo guardado se interpreta con tolerancia: un valor desconocido vuelve al default. */
        fun desdeMinutos(minutos: Long?): Anticipacion =
            entries.firstOrNull { it.minutos == minutos } ?: POR_DEFECTO
    }
}
