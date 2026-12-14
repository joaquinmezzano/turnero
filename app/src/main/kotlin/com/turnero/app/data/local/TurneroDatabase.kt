package com.turnero.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.turnero.app.data.local.dao.BloqueoDao
import com.turnero.app.data.local.dao.ClienteDao
import com.turnero.app.data.local.dao.HorarioAtencionDao
import com.turnero.app.data.local.dao.ServicioDao
import com.turnero.app.data.local.dao.TurnoDao
import com.turnero.app.data.local.entity.BloqueoEntity
import com.turnero.app.data.local.entity.ClienteEntity
import com.turnero.app.data.local.entity.HorarioAtencionEntity
import com.turnero.app.data.local.entity.ServicioEntity
import com.turnero.app.data.local.entity.TurnoEntity

/**
 * Base de datos de la app, versión 5.
 *
 * **Por qué sube a 5 sin `Migration`.** Ninguna versión de la 1 a la 4 salió de desarrollo:
 * los slices 3, 4 y 5 se cerraron sin publicar nada. No hay usuarios a los que migrarles la
 * agenda, y escribir una `Migration(4, 5)` que solo crea `horarios_atencion` igual sería una
 * mentira verosímil: parecería que el esquema v4 está en producción y alguien la probaría
 * contra una base que nunca existió fuera de un emulador. Por eso se borró `4.json` y se
 * exporta solo `5.json`: el historial de esquemas tiene que contar la historia real del
 * proyecto, no una inventada. Mismo criterio que las subas anteriores.
 *
 * **Por qué no `fallbackToDestructiveMigration()`.** Ver el KDoc de `DatabaseModule.kt`.
 * La primera versión que salga a un dispositivo real es la que tiene que respaldar este
 * esquema con una `Migration` de verdad, y eso es trabajo del slice que la publique, no de
 * este.
 *
 * `exportSchema = true` vuelca el esquema a `app/schemas/` en cada build: sin esos JSON no
 * se pueden testear migraciones, así que van versionados en git.
 */
@Database(
    entities = [
        ClienteEntity::class,
        ServicioEntity::class,
        TurnoEntity::class,
        BloqueoEntity::class,
        HorarioAtencionEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TurneroDatabase : RoomDatabase() {

    abstract fun clienteDao(): ClienteDao

    abstract fun servicioDao(): ServicioDao

    abstract fun turnoDao(): TurnoDao

    abstract fun bloqueoDao(): BloqueoDao

    abstract fun horarioAtencionDao(): HorarioAtencionDao
}
