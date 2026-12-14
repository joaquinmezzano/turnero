package com.turnero.app.testing

import com.turnero.app.domain.model.HorarioAtencion
import com.turnero.app.domain.model.HorarioSemanal
import com.turnero.app.domain.model.VentanaAtencion
import com.turnero.app.domain.repository.HorarioAtencionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.UUID

/**
 * Falso en memoria de [HorarioAtencionRepository].
 *
 * A diferencia de los falsos de turnos y bloqueos, la lectura es un `MutableStateFlow` y no
 * un `Channel`: el horario es configuración, emite **siempre** el valor actual a cada
 * colector (como Room) y varios use cases de la misma pantalla lo pueden observar a la vez.
 * Sin filas, el horario es el por defecto: los tests que no lo tocan se comportan como antes
 * del Slice 6.
 *
 * El upsert por día reproduce el del repositorio real: conserva `id` y `createdAt` de la
 * fila existente.
 */
class FakeHorarioAtencionRepository : HorarioAtencionRepository {

    private val filas = MutableStateFlow<Map<DayOfWeek, HorarioAtencion>>(emptyMap())

    /** Nombres de los métodos llamados, en orden de invocación. */
    val llamadas = mutableListOf<String>()

    var falloGuardar: Throwable? = null
    var falloObtenerVentana: Throwable? = null

    fun guardado(dia: DayOfWeek): HorarioAtencion? = filas.value[dia]

    /** Siembra un día abierto de [desde] a [hasta] (cierre exclusivo). */
    fun abrir(dia: DayOfWeek, desde: Int, hasta: Int) {
        sembrar(horario(dia, abierto = true, desde = desde, hasta = hasta))
    }

    /** Siembra un día cerrado. */
    fun cerrar(dia: DayOfWeek) {
        sembrar(horario(dia, abierto = false, desde = 8, hasta = 23))
    }

    fun sembrar(horario: HorarioAtencion) {
        filas.value += horario.diaSemana to horario
    }

    override fun observarSemana(): Flow<HorarioSemanal> =
        filas.map { HorarioSemanal.desde(it.values.toList()) }

    override suspend fun obtenerVentana(dia: DayOfWeek): Result<VentanaAtencion?> {
        llamadas += "obtenerVentana"
        falloObtenerVentana?.let { return Result.failure(it) }
        return Result.success(HorarioSemanal.desde(filas.value.values.toList()).ventana(dia))
    }

    override suspend fun guardar(horario: HorarioAtencion): Result<Unit> {
        llamadas += "guardar"
        falloGuardar?.let { return Result.failure(it) }
        val existente = filas.value[horario.diaSemana]
        sembrar(
            if (existente == null) {
                horario
            } else {
                horario.copy(id = existente.id, createdAt = existente.createdAt)
            },
        )
        return Result.success(Unit)
    }
}

/** Horario de un día con horas en punto, sellado con [INSTANTE_BASE]. */
fun horario(
    dia: DayOfWeek,
    abierto: Boolean = true,
    desde: Int = 8,
    hasta: Int = 23,
    id: UUID = UUID.randomUUID(),
): HorarioAtencion = HorarioAtencion(
    id = id,
    diaSemana = dia,
    abierto = abierto,
    horaInicio = LocalTime.of(desde, 0),
    horaFin = LocalTime.of(hasta, 0),
    createdAt = INSTANTE_BASE,
    updatedAt = INSTANTE_BASE,
    deletedAt = null,
)
