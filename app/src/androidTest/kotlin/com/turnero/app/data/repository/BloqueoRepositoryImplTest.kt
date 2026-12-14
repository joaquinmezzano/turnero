package com.turnero.app.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.InMemoryTurneroDatabaseRule
import com.turnero.app.testing.bloqueo
import com.turnero.app.testing.entidadTurno
import com.turnero.app.testing.instanteDeTurno
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `BloqueoRepositoryImpl` contra Room de verdad.
 *
 * **Por que contra Room.** El solapamiento de un bloqueo es doble: contra turnos bloqueantes
 * y contra otros bloqueos, y el chequeo y la escritura tienen que correr en la misma
 * transaccion. Un fake que lo reprodujera estaria probando el fake; aca se verifica que el
 * SQL implemente `seSolapan` y que un rechazo no deje filas a medias.
 *
 * Nombres en camelCase por la misma razon que [TurnoRepositoryImplTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BloqueoRepositoryImplTest {

    @get:Rule
    val baseDeDatos = InMemoryTurneroDatabaseRule()

    private val repositorio: BloqueoRepositoryImpl by lazy {
        BloqueoRepositoryImpl(baseDeDatos.bloqueoDao, baseDeDatos.turnoDao, baseDeDatos.db)
    }

    // ---------------------------------------------------------------- crear contra turnos

    @Test
    fun crearEnUnaHoraLibreInsertaElBloqueo() = runTest {
        val nuevo = bloqueo(
            inicio = instanteDeTurno(10),
            fin = instanteDeTurno(11),
            motivo = "Feriado",
        )

        val resultado = repositorio.crear(nuevo)

        assertEquals(nuevo.id, resultado.getOrNull())
        assertEquals("Feriado", repositorio.obtenerPorId(nuevo.id).getOrNull()?.motivo)
        assertEquals(1, contarBloqueos())
    }

    @Test
    fun crearFallaConSolapaConTurnoSobreUnTurnoPendiente() = runTest {
        insertarTurno(hora = 10, duracionMin = 30, estado = EstadoTurno.PENDIENTE)

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertEquals(ErrorBloqueo.SolapaConTurno, resultado.exceptionOrNull())
        assertEquals("el rechazo no puede dejar filas", 0, contarBloqueos())
    }

    @Test
    fun crearFallaConSolapaConTurnoSobreUnTurnoConfirmado() = runTest {
        insertarTurno(hora = 10, estado = EstadoTurno.CONFIRMADO)

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertEquals(ErrorBloqueo.SolapaConTurno, resultado.exceptionOrNull())
    }

    @Test
    fun crearFallaConSolapaConTurnoSobreUnTurnoAtendido() = runTest {
        insertarTurno(hora = 10, estado = EstadoTurno.ATENDIDO)

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertEquals(ErrorBloqueo.SolapaConTurno, resultado.exceptionOrNull())
    }

    @Test
    fun crearPermiteBloquearSobreUnTurnoAusente() = runTest {
        insertarTurno(hora = 10, estado = EstadoTurno.AUSENTE)

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertTrue(resultado.isSuccess)
    }

    @Test
    fun crearPermiteBloquearSobreUnTurnoCancelado() = runTest {
        insertarTurno(hora = 10, estado = EstadoTurno.CANCELADO)

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertTrue(resultado.isSuccess)
    }

    @Test
    fun crearPermiteElBloqueoQueEmpiezaCuandoTerminaElTurno() = runTest {
        insertarTurno(hora = 9, duracionMin = 30, estado = EstadoTurno.PENDIENTE)

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertTrue(resultado.isSuccess)
    }

    // ---------------------------------------------------------------- crear contra bloqueos

    @Test
    fun crearFallaConSolapaConBloqueoSiYaHayOtroBloqueo() = runTest {
        repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        ).getOrThrow()

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(12)),
        )

        assertEquals(ErrorBloqueo.SolapaConBloqueo, resultado.exceptionOrNull())
        assertEquals(1, contarBloqueos())
    }

    @Test
    fun crearPermiteBloqueosAdyacentes() = runTest {
        repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        ).getOrThrow()

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(11), fin = instanteDeTurno(12)),
        )

        assertTrue(resultado.isSuccess)
        assertEquals(2, contarBloqueos())
    }

    @Test
    fun cuandoHayTurnoYBloqueoGanaElErrorDeTurno() = runTest {
        insertarTurno(hora = 10, estado = EstadoTurno.PENDIENTE)
        baseDeDatos.bloqueoDao.insertar(
            com.turnero.app.testing.entidadBloqueo(
                inicio = instanteDeTurno(10),
                fin = instanteDeTurno(11),
            ),
        )

        val resultado = repositorio.crear(
            bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)),
        )

        assertEquals(ErrorBloqueo.SolapaConTurno, resultado.exceptionOrNull())
    }

    @Test
    fun dosCrearSimultaneosSobreLaMismaHoraSoloDejanUnaFila() = runTest {
        val primero = bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        val segundo = bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))

        val resultados = listOf(
            async(Dispatchers.Default) { repositorio.crear(primero) },
            async(Dispatchers.Default) { repositorio.crear(segundo) },
        ).awaitAll()

        assertEquals("Tiene que ganar exactamente uno", 1, resultados.count { it.isSuccess })
        assertEquals(
            ErrorBloqueo.SolapaConBloqueo,
            resultados.first { it.isFailure }.exceptionOrNull(),
        )
        assertEquals(1, contarBloqueos())
    }

    // ---------------------------------------------------------------- actualizar

    @Test
    fun actualizarPermiteEditarseASiMismo() = runTest {
        val existente = bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        repositorio.crear(existente).getOrThrow()

        val resultado = repositorio.actualizar(
            existente.copy(
                fin = instanteDeTurno(12),
                motivo = "Cambio de planes",
                updatedAt = INSTANTE_BASE.plusSeconds(60),
            ),
        )

        assertTrue(resultado.isSuccess)
        val leido = repositorio.obtenerPorId(existente.id).getOrNull()!!
        assertEquals(instanteDeTurno(12), leido.fin)
        assertEquals("Cambio de planes", leido.motivo)
    }

    @Test
    fun actualizarRechazaMoverseSobreOtroBloqueo() = runTest {
        val primero = bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        val segundo = bloqueo(inicio = instanteDeTurno(12), fin = instanteDeTurno(13))
        repositorio.crear(primero).getOrThrow()
        repositorio.crear(segundo).getOrThrow()

        val resultado = repositorio.actualizar(segundo.copy(inicio = instanteDeTurno(10)))

        assertEquals(ErrorBloqueo.SolapaConBloqueo, resultado.exceptionOrNull())
        assertEquals(
            "el fallo revierte la transaccion entera",
            instanteDeTurno(12),
            repositorio.obtenerPorId(segundo.id).getOrNull()?.inicio,
        )
    }

    @Test
    fun actualizarRechazaMoverseSobreUnTurno() = runTest {
        val existente = bloqueo(inicio = instanteDeTurno(12), fin = instanteDeTurno(13))
        repositorio.crear(existente).getOrThrow()
        insertarTurno(hora = 10, estado = EstadoTurno.CONFIRMADO)

        val resultado = repositorio.actualizar(existente.copy(inicio = instanteDeTurno(10)))

        assertEquals(ErrorBloqueo.SolapaConTurno, resultado.exceptionOrNull())
    }

    @Test
    fun actualizarUnBloqueoInexistenteDevuelveNoExiste() = runTest {
        val resultado = repositorio.actualizar(bloqueo())

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
    }

    @Test
    fun actualizarUnBloqueoLiberadoDevuelveNoExisteYNoLoResucita() = runTest {
        val existente = bloqueo()
        repositorio.crear(existente).getOrThrow()
        repositorio.eliminar(existente.id, INSTANTE_BASE.plusSeconds(60)).getOrThrow()

        val resultado = repositorio.actualizar(
            existente.copy(
                motivo = "Reabierto",
                updatedAt = INSTANTE_BASE.plusSeconds(120),
            ),
        )

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
        assertNull(repositorio.obtenerPorId(existente.id).getOrNull())
    }

    // ---------------------------------------------------------------- eliminar

    @Test
    fun eliminarMarcaDeletedAtYDejaDeAparecerEnLaAgenda() = runTest {
        val existente = bloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        repositorio.crear(existente).getOrThrow()

        repositorio.eliminar(existente.id, INSTANTE_BASE.plusSeconds(60)).getOrThrow()

        assertNull(repositorio.obtenerPorId(existente.id).getOrNull())
        val delDia = repositorio.observarEnRango(
            desde = instanteDeTurno(0),
            hasta = instanteDeTurno(0, dia = 17),
        ).first()
        assertTrue(delDia.isEmpty())
        assertEquals("la fila no se destruye: habilita el sync futuro", 1, contarBloqueos())
    }

    @Test
    fun eliminarDosVecesDevuelveNoExisteLaSegunda() = runTest {
        val existente = bloqueo()
        repositorio.crear(existente).getOrThrow()
        repositorio.eliminar(existente.id, INSTANTE_BASE.plusSeconds(60)).getOrThrow()

        val resultado = repositorio.eliminar(existente.id, INSTANTE_BASE.plusSeconds(120))

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
    }

    @Test
    fun eliminarUnIdInexistenteDevuelveNoExiste() = runTest {
        val resultado = repositorio.eliminar(
            java.util.UUID.randomUUID(),
            INSTANTE_BASE.plusSeconds(60),
        )

        assertEquals(ErrorBloqueo.NoExiste, resultado.exceptionOrNull())
    }

    // ---------------------------------------------------------------- helpers

    private suspend fun insertarTurno(
        hora: Int,
        duracionMin: Int = 30,
        estado: EstadoTurno = EstadoTurno.PENDIENTE,
    ) {
        baseDeDatos.turnoDao.insertar(
            entidadTurno(
                inicio = instanteDeTurno(hora),
                duracionMin = duracionMin,
                estado = estado,
            ),
        )
    }

    private fun contarBloqueos(): Int =
        baseDeDatos.db.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM bloqueos")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getInt(0)
            }
}
