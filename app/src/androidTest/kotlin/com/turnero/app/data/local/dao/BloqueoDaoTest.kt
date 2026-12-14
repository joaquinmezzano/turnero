package com.turnero.app.data.local.dao

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.InMemoryTurneroDatabaseRule
import com.turnero.app.testing.entidadBloqueo
import com.turnero.app.testing.inicioDelDia
import com.turnero.app.testing.instanteDeTurno
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests del DAO de bloqueos contra Room de verdad.
 *
 * Dos reglas que solo se pueden comprobar con SQL:
 *
 * 1. **`deletedAt IS NULL` en toda query.** Un bloqueo liberado no puede seguir ocupando la
 *    agenda ni reaparecer al editar.
 * 2. **El intervalo semiabierto `[inicio, fin)`.** Un bloqueo que termina 12:00 no puede
 *    aparecer en el dia que arranca 12:00 ni bloquear un turno a esa hora.
 *
 * Nombres en camelCase por la misma razon que [TurnoDaoTest]: D8 rechaza los backticks en
 * `androidTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class BloqueoDaoTest {

    @get:Rule
    val baseDeDatos = InMemoryTurneroDatabaseRule()

    private val dao: BloqueoDao get() = baseDeDatos.bloqueoDao

    // ---------------------------------------------------------------- observarDelDia

    @Test
    fun observarDelDiaDevuelveLosBloqueosDelRangoOrdenadosPorInicio() = runTest {
        dao.insertar(entidadBloqueo(inicio = instanteDeTurno(12), fin = instanteDeTurno(13)))
        dao.insertar(entidadBloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11)))
        dao.insertar(entidadBloqueo(inicio = instanteDeTurno(21), fin = instanteDeTurno(22)))

        val delDia = dao.observarDelDia(inicioDelDia(), instanteDeTurno(0, dia = 17)).first()

        assertEquals(
            listOf(instanteDeTurno(10), instanteDeTurno(12), instanteDeTurno(21)),
            delDia.map { it.inicio },
        )
    }

    @Test
    fun observarDelDiaIncluyeElBloqueoMultiDiaQueSeCruzaConElRango() = runTest {
        // Empezo ayer a las 20:00 y termina hoy a las 09:00: tiene que aparecer, porque la
        // agenda tiene que pintar la parte del bloqueo que cae en el dia visible.
        val multiDia = entidadBloqueo(
            inicio = instanteDeTurno(20, dia = 15),
            fin = instanteDeTurno(9, dia = 16),
        )
        // Empieza justo en el limite superior: es del dia siguiente.
        val delDiaSiguiente = entidadBloqueo(
            inicio = instanteDeTurno(0, dia = 17),
            fin = instanteDeTurno(8, dia = 17),
        )
        dao.insertar(multiDia)
        dao.insertar(delDiaSiguiente)

        val delDia = dao.observarDelDia(inicioDelDia(), instanteDeTurno(0, dia = 17)).first()

        assertEquals(listOf(multiDia.id), delDia.map { it.id })
    }

    @Test
    fun unBloqueoQueTerminaEnElLimiteInferiorNoAparece() = runTest {
        // [06:00, 08:00) contra [08:00, 24:00): se tocan pero no se solapan. El rango de la
        // consulta arranca a las 08:00 a proposito: con `inicioDelDia()` (00:00) el bloqueo
        // si cae adentro y el test no probaria el limite semiabierto.
        val anterior = entidadBloqueo(
            inicio = instanteDeTurno(6),
            fin = instanteDeTurno(8),
        )
        dao.insertar(anterior)

        val delDia = dao.observarDelDia(instanteDeTurno(8), instanteDeTurno(0, dia = 17)).first()

        assertTrue(delDia.isEmpty())
    }

    @Test
    fun unBloqueoSoftDeletedDesapareceDeObservarDelDia() = runTest {
        val liberado = entidadBloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        val vivo = entidadBloqueo(inicio = instanteDeTurno(12), fin = instanteDeTurno(13))
        dao.insertar(liberado)
        dao.insertar(vivo)

        dao.marcarEliminado(liberado.id, INSTANTE_BASE.plusSeconds(60))

        // El vivo es el control: sin el, una query que devolviera vacio por otra razon
        // pasaria este test sin comprobar el filtro.
        val delDia = dao.observarDelDia(inicioDelDia(), instanteDeTurno(0, dia = 17)).first()
        assertEquals(listOf(vivo.id), delDia.map { it.id })
    }

    // ---------------------------------------------------------------- obtenerPorId

    @Test
    fun obtenerPorIdDevuelveElBloqueoVivo() = runTest {
        val guardado = entidadBloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        dao.insertar(guardado)

        assertEquals(guardado, dao.obtenerPorId(guardado.id))
    }

    @Test
    fun obtenerPorIdNoDevuelveUnBloqueoSoftDeleted() = runTest {
        val liberado = entidadBloqueo()
        dao.insertar(liberado)
        dao.marcarEliminado(liberado.id, INSTANTE_BASE.plusSeconds(60))

        assertNull(dao.obtenerPorId(liberado.id))
    }

    @Test
    fun obtenerPorIdDevuelveNullParaUnIdInexistente() = runTest {
        assertNull(dao.obtenerPorId(java.util.UUID.randomUUID()))
    }

    // ---------------------------------------------------------------- obtenerQueSolapan

    @Test
    fun obtenerQueSolapanEsSemiabiertoYNoCuentaElBorde() = runTest {
        val queTerminaALas10 = entidadBloqueo(
            inicio = instanteDeTurno(9),
            fin = instanteDeTurno(10),
        )
        val queEmpiezaALas11 = entidadBloqueo(
            inicio = instanteDeTurno(11),
            fin = instanteDeTurno(12),
        )
        dao.insertar(queTerminaALas10)
        dao.insertar(queEmpiezaALas11)

        val solapados = dao.obtenerQueSolapan(
            desde = instanteDeTurno(10),
            hasta = instanteDeTurno(11),
            excluirId = null,
        )

        assertTrue("tocar el borde no es solaparse", solapados.isEmpty())
    }

    @Test
    fun obtenerQueSolapanExcluyeElPropioId() = runTest {
        val propio = entidadBloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        dao.insertar(propio)

        val solapados = dao.obtenerQueSolapan(
            desde = instanteDeTurno(10),
            hasta = instanteDeTurno(11),
            excluirId = propio.id,
        )

        assertTrue(solapados.isEmpty())
    }

    @Test
    fun obtenerQueSolapanIgnoraLosSoftDeleted() = runTest {
        val liberado = entidadBloqueo(inicio = instanteDeTurno(10), fin = instanteDeTurno(11))
        dao.insertar(liberado)
        dao.marcarEliminado(liberado.id, INSTANTE_BASE.plusSeconds(60))

        val solapados = dao.obtenerQueSolapan(
            desde = instanteDeTurno(10),
            hasta = instanteDeTurno(11),
            excluirId = null,
        )

        assertTrue(solapados.isEmpty())
    }

    // ---------------------------------------------------------------- actualizar / eliminar

    @Test
    fun actualizarCambiaElRangoYElMotivo() = runTest {
        val original = entidadBloqueo(
            inicio = instanteDeTurno(10),
            fin = instanteDeTurno(11),
            motivo = "Feriado",
        )
        dao.insertar(original)
        val momento = INSTANTE_BASE.plusSeconds(60)

        val filas = dao.actualizar(
            id = original.id,
            inicio = instanteDeTurno(14),
            fin = instanteDeTurno(16),
            motivo = null,
            updatedAt = momento,
        )

        assertEquals(1, filas)
        val leido = dao.obtenerPorId(original.id)!!
        assertEquals(instanteDeTurno(14), leido.inicio)
        assertEquals(instanteDeTurno(16), leido.fin)
        assertNull(leido.motivo)
        assertEquals(momento, leido.updatedAt)
    }

    @Test
    fun actualizarUnSoftDeletedDevuelveCeroYNoLoResucita() = runTest {
        val liberado = entidadBloqueo()
        dao.insertar(liberado)
        dao.marcarEliminado(liberado.id, INSTANTE_BASE.plusSeconds(60))

        val filas = dao.actualizar(
            id = liberado.id,
            inicio = instanteDeTurno(14),
            fin = instanteDeTurno(16),
            motivo = null,
            updatedAt = INSTANTE_BASE.plusSeconds(120),
        )

        assertEquals(0, filas)
        assertNull(dao.obtenerPorId(liberado.id))
    }

    @Test
    fun marcarEliminadoNoPisaLaFechaOriginalEnLaSegundaBaja() = runTest {
        val original = entidadBloqueo()
        dao.insertar(original)
        val primera = INSTANTE_BASE.plusSeconds(60)
        dao.marcarEliminado(original.id, primera)

        val segunda = dao.marcarEliminado(original.id, INSTANTE_BASE.plusSeconds(120))

        assertEquals(0, segunda)
        val fila = baseDeDatos.db.openHelper.readableDatabase
            .query("SELECT deletedAt FROM bloqueos")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getLong(0)
            }
        assertEquals(primera.toEpochMilli(), fila)
    }
}
