package com.turnero.app.testing

import com.turnero.app.domain.model.Bloqueo
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.repository.BloqueoRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import java.time.Instant
import java.util.UUID

/**
 * Falso en memoria de [BloqueoRepository].
 *
 * Reproduce el borrado lógico (`eliminar` marca `deletedAt` y la fila sigue en el almacén) y
 * expone `llamadas` para afirmar que una validación no llegó al repositorio.
 *
 * **El solapamiento NO se implementa acá.** En el repositorio real vive dentro de una
 * transacción de Room y un falso que lo reprodujera estaría probando el falso. El choque se
 * cubre contra Room en `androidTest`; para el camino de error alcanza con [falloCrear] y
 * [falloActualizar].
 */
class FakeBloqueoRepository : BloqueoRepository {

    private val almacen = LinkedHashMap<UUID, Bloqueo>()

    /**
     * El `Flow` se arma por lectura, no una vez y guardado: después de [fallarLectura] el
     * canal viejo está cerrado y un `Flow` guardado seguiría apuntando a él.
     */
    private var consultaDelDia: Channel<List<Bloqueo>> = nuevoCanalDelDia()

    /** Nombres de los métodos llamados, en orden de invocación. */
    val llamadas = mutableListOf<String>()

    /** Rangos `[desde, hasta)` con los que se pidió `observarEnRango`, en orden. */
    val rangos = mutableListOf<Pair<Instant, Instant>>()

    /** Fallos forzados, uno por operación. `null` = la operación funciona. */
    var falloObtenerPorId: Throwable? = null
    var falloCrear: Throwable? = null
    var falloActualizar: Throwable? = null
    var falloEliminar: Throwable? = null

    /** Fallo que todavía no vio ninguna colección, para que lo vea la próxima. */
    private var falloPendiente: Throwable? = null

    var coleccionesActivas: Int = 0
        private set

    fun vivos(): List<Bloqueo> = almacen.values.filter { it.deletedAt == null }

    /**
     * La fila tal cual está guardada, **incluida si está soft-deleted**. Es la única forma de
     * comprobar que la baja lógica dejó la fila y solo le puso `deletedAt`.
     */
    fun almacenado(id: UUID): Bloqueo =
        checkNotNull(almacen[id]) { "No hay ninguna fila guardada con el id $id" }

    fun guardar(bloqueo: Bloqueo) {
        almacen[bloqueo.id] = bloqueo
    }

    /** Da de baja el id sin marcar `deletedAt`: simula un registro que nunca existió. */
    fun olvidar(id: UUID) {
        almacen.remove(id)
    }

    suspend fun emitirDelDia(bloqueos: List<Bloqueo>) {
        consultaDelDia.send(bloqueos)
    }

    /** Rompe la lectura como lo haría SQLite y reabre el canal para la próxima lectura. */
    fun fallarLectura(error: Throwable) {
        if (coleccionesActivas == 0) falloPendiente = error
        consultaDelDia.close(error)
        consultaDelDia = nuevoCanalDelDia()
    }

    override fun observarEnRango(desde: Instant, hasta: Instant): Flow<List<Bloqueo>> {
        rangos += desde to hasta
        return consultaDelDia.receiveAsFlow()
            .onStart {
                coleccionesActivas++
                falloPendiente?.let { fallo ->
                    falloPendiente = null
                    throw fallo
                }
            }
            .onCompletion { coleccionesActivas-- }
    }

    override suspend fun obtenerPorId(id: UUID): Result<Bloqueo?> {
        llamadas += "obtenerPorId"
        falloObtenerPorId?.let { return Result.failure(it) }
        return Result.success(almacen[id]?.takeIf { it.deletedAt == null })
    }

    override suspend fun crear(bloqueo: Bloqueo): Result<UUID> {
        llamadas += "crear"
        falloCrear?.let { return Result.failure(it) }
        almacen[bloqueo.id] = bloqueo
        return Result.success(bloqueo.id)
    }

    override suspend fun actualizar(bloqueo: Bloqueo): Result<Unit> {
        llamadas += "actualizar"
        falloActualizar?.let { return Result.failure(it) }
        val vivo = almacen[bloqueo.id]?.takeIf { it.deletedAt == null }
            ?: return Result.failure(ErrorBloqueo.NoExiste)
        almacen[vivo.id] = bloqueo
        return Result.success(Unit)
    }

    override suspend fun eliminar(id: UUID, momento: Instant): Result<Unit> {
        llamadas += "eliminar"
        falloEliminar?.let { return Result.failure(it) }
        val vivo = almacen[id]?.takeIf { it.deletedAt == null }
            ?: return Result.failure(ErrorBloqueo.NoExiste)
        almacen[id] = vivo.copy(deletedAt = momento, updatedAt = momento)
        return Result.success(Unit)
    }

    private fun nuevoCanalDelDia(): Channel<List<Bloqueo>> = Channel(Channel.BUFFERED)
}
