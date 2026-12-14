package com.turnero.app.data.preferencias

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.turnero.app.domain.recordatorio.Anticipacion
import com.turnero.app.domain.recordatorio.PreferenciasRecordatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Un único archivo de DataStore para toda la app. El delegado garantiza una sola instancia
 * por proceso: dos `DataStore` sobre el mismo archivo lanzan `IllegalStateException`.
 */
private val Context.preferenciasTurnero: DataStore<Preferences> by preferencesDataStore(name = "preferencias")

/**
 * Implementación DataStore de [PreferenciasRecordatorio]. Es la base de las preferencias de
 * la app: el Slice 8 agrega sus claves acá.
 *
 * La anticipación se guarda en **minutos** y no por nombre de constante; `-1` significa "sin
 * recordatorio" (DataStore no guarda `null`).
 */
@Singleton
class PreferenciasDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : PreferenciasRecordatorio {

    private val store: DataStore<Preferences> get() = context.preferenciasTurnero

    override val anticipacion: Flow<Anticipacion> = store.data
        .map { prefs ->
            when (val minutos = prefs[CLAVE_ANTICIPACION]) {
                null -> Anticipacion.POR_DEFECTO
                SIN_RECORDATORIO -> Anticipacion.SIN_RECORDATORIO
                else -> Anticipacion.desdeMinutos(minutos)
            }
        }
        .distinctUntilChanged()

    override suspend fun guardarAnticipacion(anticipacion: Anticipacion) {
        store.edit { it[CLAVE_ANTICIPACION] = anticipacion.minutos ?: SIN_RECORDATORIO }
    }

    override suspend fun permisoNotificacionesPedido(): Boolean =
        store.data.first()[CLAVE_PERMISO_PEDIDO] ?: false

    override suspend fun marcarPermisoNotificacionesPedido() {
        store.edit { it[CLAVE_PERMISO_PEDIDO] = true }
    }

    private companion object {
        const val SIN_RECORDATORIO = -1L
        val CLAVE_ANTICIPACION = longPreferencesKey("recordatorio_anticipacion_min")
        val CLAVE_PERMISO_PEDIDO = booleanPreferencesKey("permiso_notificaciones_pedido")
    }
}
