package com.turnero.app.data.local

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalTime

/**
 * Convertidores de tipo de Room.
 *
 * `Instant` y `LocalTime`, que Room no soporta. `UUID` se persiste nativamente (BLOB de 16
 * bytes) y los enums tambien, asi que no se tocan: un converter de mas es una
 * superficie de bug mas. Agregar uno ademas cambiaria la afinidad de la columna, el
 * `identityHash` del schema y volveria obligatoria una migracion sobre una base ya
 * distribuida.
 *
 * La firma acepta y devuelve nullables porque `deletedAt` es nullable. Si las firmas
 * fueran no-null, Room no encontraria converter para las columnas anulables y el
 * `ksp` falla en tiempo de compilacion.
 *
 * `LocalTime` se guarda como **minutos desde 00:00** (`INTEGER`), no como texto: el horario
 * de atención es siempre en punto, y un entero ordena y compara bien en SQL. Los segundos se
 * descartan a propósito.
 */
class Converters {

    @TypeConverter
    fun instantALong(valor: Instant?): Long? = valor?.toEpochMilli()

    @TypeConverter
    fun longAInstant(valor: Long?): Instant? = valor?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun localTimeAMinutos(valor: LocalTime?): Int? = valor?.let { it.hour * MINUTOS_POR_HORA + it.minute }

    @TypeConverter
    fun minutosALocalTime(valor: Int?): LocalTime? =
        valor?.let { LocalTime.of(it / MINUTOS_POR_HORA, it % MINUTOS_POR_HORA) }

    private companion object {
        const val MINUTOS_POR_HORA = 60
    }
}
