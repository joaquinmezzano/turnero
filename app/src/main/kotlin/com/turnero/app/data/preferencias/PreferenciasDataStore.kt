package com.turnero.app.data.preferencias

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.turnero.app.domain.apariencia.Apariencia
import com.turnero.app.domain.apariencia.ModoTema
import com.turnero.app.domain.apariencia.PreferenciasApariencia
import com.turnero.app.domain.contacto.PreferenciasContacto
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
 * Implementación DataStore de [PreferenciasRecordatorio], [PreferenciasContacto] y
 * [PreferenciasApariencia]: todas las preferencias de la app viven en un solo archivo.
 *
 * La anticipación se guarda en **minutos** y no por nombre de constante; `-1` significa "sin
 * recordatorio" (DataStore no guarda `null`). La plantilla de mensaje ausente significa "la
 * plantilla por defecto"; para volver a ella se **borra** la clave. El modo de tema se guarda
 * por **nombre** de constante: un nombre desconocido (renombrado en una versión futura) cae
 * en el default en vez de romper.
 */
@Singleton
class PreferenciasDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : PreferenciasRecordatorio, PreferenciasContacto, PreferenciasApariencia {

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

    override val plantilla: Flow<String?> = store.data
        .map { it[CLAVE_PLANTILLA] }
        .distinctUntilChanged()

    override val prefijoPais: Flow<String> = store.data
        .map { it[CLAVE_PREFIJO_PAIS].orEmpty() }
        .distinctUntilChanged()

    override suspend fun guardarPlantilla(plantilla: String?) {
        store.edit { if (plantilla == null) it.remove(CLAVE_PLANTILLA) else it[CLAVE_PLANTILLA] = plantilla }
    }

    override suspend fun guardarPrefijoPais(prefijo: String) {
        store.edit { it[CLAVE_PREFIJO_PAIS] = prefijo }
    }

    override val apariencia: Flow<Apariencia> = store.data
        .map { prefs ->
            Apariencia(
                modo = prefs[CLAVE_MODO_TEMA]
                    ?.let { nombre -> ModoTema.entries.firstOrNull { it.name == nombre } }
                    ?: ModoTema.SISTEMA,
                colorDinamico = prefs[CLAVE_COLOR_DINAMICO] ?: true,
            )
        }
        .distinctUntilChanged()

    override suspend fun guardarModoTema(modo: ModoTema) {
        store.edit { it[CLAVE_MODO_TEMA] = modo.name }
    }

    override suspend fun guardarColorDinamico(activado: Boolean) {
        store.edit { it[CLAVE_COLOR_DINAMICO] = activado }
    }

    private companion object {
        const val SIN_RECORDATORIO = -1L
        val CLAVE_ANTICIPACION = longPreferencesKey("recordatorio_anticipacion_min")
        val CLAVE_PERMISO_PEDIDO = booleanPreferencesKey("permiso_notificaciones_pedido")
        val CLAVE_PLANTILLA = stringPreferencesKey("contacto_plantilla")
        val CLAVE_PREFIJO_PAIS = stringPreferencesKey("contacto_prefijo_pais")
        val CLAVE_MODO_TEMA = stringPreferencesKey("apariencia_modo_tema")
        val CLAVE_COLOR_DINAMICO = booleanPreferencesKey("apariencia_color_dinamico")
    }
}
