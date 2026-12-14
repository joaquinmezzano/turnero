package com.turnero.app.testing

import com.turnero.app.domain.recordatorio.Anticipacion
import com.turnero.app.domain.recordatorio.PreferenciasRecordatorio
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Falso en memoria de [PreferenciasRecordatorio], con el mismo default que DataStore. */
class FakePreferenciasRecordatorio(
    inicial: Anticipacion = Anticipacion.POR_DEFECTO,
) : PreferenciasRecordatorio {

    private val actual = MutableStateFlow(inicial)

    override val anticipacion: Flow<Anticipacion> = actual

    var permisoPedido: Boolean = false

    /** Fallo forzado de [guardarAnticipacion]. `null` = funciona. */
    var falloGuardar: Throwable? = null

    /** Valor actual, para afirmar lo guardado sin colectar. */
    val valor: Anticipacion get() = actual.value

    override suspend fun guardarAnticipacion(anticipacion: Anticipacion) {
        falloGuardar?.let { throw it }
        actual.value = anticipacion
    }

    override suspend fun permisoNotificacionesPedido(): Boolean = permisoPedido

    override suspend fun marcarPermisoNotificacionesPedido() {
        permisoPedido = true
    }
}
