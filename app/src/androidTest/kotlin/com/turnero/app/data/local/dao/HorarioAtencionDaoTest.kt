package com.turnero.app.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.turnero.app.testing.INSTANTE_BASE
import com.turnero.app.testing.InMemoryTurneroDatabaseRule
import com.turnero.app.testing.entidadHorario
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Tests del DAO de horarios de atención contra Room de verdad.
 *
 * Tres cosas que solo se comprueban con SQL: el filtro `deletedAt IS NULL`, el índice único
 * por día y el converter `LocalTime ↔ minutos`. Nombres en camelCase: D8 rechaza los
 * backticks en `androidTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HorarioAtencionDaoTest {

    @get:Rule
    val baseDeDatos = InMemoryTurneroDatabaseRule()

    private val dao: HorarioAtencionDao get() = baseDeDatos.horarioAtencionDao

    @Test
    fun observarTodosNoDevuelveFilasBorradas() = runTest {
        dao.insertar(entidadHorario(dia = DayOfWeek.MONDAY))
        dao.insertar(entidadHorario(dia = DayOfWeek.TUESDAY, deletedAt = INSTANTE_BASE))

        val vivos = dao.observarTodos().first()

        assertEquals(listOf(DayOfWeek.MONDAY), vivos.map { it.diaSemana })
    }

    @Test
    fun obtenerPorDiaIgnoraLaFilaBorrada() = runTest {
        dao.insertar(entidadHorario(dia = DayOfWeek.FRIDAY, deletedAt = INSTANTE_BASE))

        assertNull(dao.obtenerPorDia(DayOfWeek.FRIDAY))
    }

    @Test
    fun actualizarNoResucitaUnaFilaBorrada() = runTest {
        val borrada = entidadHorario(deletedAt = INSTANTE_BASE)
        dao.insertar(borrada)

        val filas = dao.actualizar(
            id = borrada.id,
            abierto = false,
            horaInicio = LocalTime.of(10, 0),
            horaFin = LocalTime.of(12, 0),
            updatedAt = INSTANTE_BASE.plusSeconds(60),
        )

        assertEquals(0, filas)
    }

    @Test
    fun elIndiceUnicoImpideDosFilasDelMismoDia() {
        runTest { dao.insertar(entidadHorario(dia = DayOfWeek.MONDAY)) }

        assertThrows(SQLiteConstraintException::class.java) {
            runTest { dao.insertar(entidadHorario(dia = DayOfWeek.MONDAY)) }
        }
    }

    @Test
    fun elConverterDeLocalTimeIdaYVuelta() = runTest {
        dao.insertar(
            entidadHorario(
                dia = DayOfWeek.SATURDAY,
                horaInicio = LocalTime.of(6, 0),
                horaFin = LocalTime.of(23, 0),
            ),
        )

        val leida = requireNotNull(dao.obtenerPorDia(DayOfWeek.SATURDAY))

        assertEquals(LocalTime.of(6, 0), leida.horaInicio)
        assertEquals(LocalTime.of(23, 0), leida.horaFin)
    }

    @Test
    fun laHoraSeGuardaComoMinutosDesdeMedianoche() = runTest {
        dao.insertar(entidadHorario(horaInicio = LocalTime.of(9, 0), horaFin = LocalTime.of(18, 0)))

        baseDeDatos.db.openHelper.readableDatabase
            .query("SELECT horaInicio, horaFin FROM horarios_atencion")
            .use { cursor ->
                cursor.moveToFirst()
                assertEquals(9 * 60, cursor.getInt(0))
                assertEquals(18 * 60, cursor.getInt(1))
            }
    }

    @Test
    fun actualizarCambiaElHorarioEnElLugar() = runTest {
        val lunes = entidadHorario()
        dao.insertar(lunes)

        dao.actualizar(
            id = lunes.id,
            abierto = false,
            horaInicio = LocalTime.of(10, 0),
            horaFin = LocalTime.of(14, 0),
            updatedAt = INSTANTE_BASE.plusSeconds(60),
        )

        val leida = requireNotNull(dao.obtenerPorDia(DayOfWeek.MONDAY))
        assertEquals(lunes.id, leida.id)
        assertFalse(leida.abierto)
        assertEquals(LocalTime.of(14, 0), leida.horaFin)
        assertEquals(lunes.createdAt, leida.createdAt)
    }
}
