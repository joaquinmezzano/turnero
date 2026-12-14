package com.turnero.app.core.notification

import android.app.PendingIntent
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.turnero.app.domain.recordatorio.Recordatorio
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Programa y cancela contra el `AlarmManager` real. `AlarmManager` no deja listar alarmas,
 * así que la existencia se verifica con `PendingIntent.getBroadcast(..., FLAG_NO_CREATE)`:
 * devuelve `null` si el `PendingIntent` del turno ya no existe.
 *
 * Nombres en camelCase: `androidTest` pasa por D8 (ver `TurnoDaoTest`).
 */
@RunWith(AndroidJUnit4::class)
class AlarmProgramadorRecordatoriosTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val programador = AlarmProgramadorRecordatorios(context)

    @After
    fun limpiar() = runTest {
        programador.reconciliar(emptyList())
    }

    @Test
    fun reconciliarProgramaLosDeseados() = runTest {
        val turnoId = UUID.randomUUID()

        programador.reconciliar(listOf(recordatorio(turnoId)))

        assertNotNull(pendingIntentDe(turnoId))
    }

    @Test
    fun reconciliarCancelaLosQueYaNoEstanDeseados() = runTest {
        val queda = UUID.randomUUID()
        val sale = UUID.randomUUID()
        programador.reconciliar(listOf(recordatorio(queda), recordatorio(sale)))

        programador.reconciliar(listOf(recordatorio(queda)))

        assertNotNull(pendingIntentDe(queda))
        assertNull(pendingIntentDe(sale))
    }

    @Test
    fun reprogramarElMismoTurnoEsIdempotente() = runTest {
        val turnoId = UUID.randomUUID()
        programador.reconciliar(listOf(recordatorio(turnoId)))
        programador.reconciliar(listOf(recordatorio(turnoId, enHoras = 3)))

        programador.reconciliar(emptyList())

        assertNull(pendingIntentDe(turnoId))
    }

    private fun recordatorio(turnoId: UUID, enHoras: Long = 2): Recordatorio {
        val momento = Instant.now().plus(Duration.ofHours(enHoras))
        return Recordatorio(
            turnoId = turnoId,
            momento = momento,
            inicioTurno = momento.plus(Duration.ofHours(1)),
            clienteNombre = "Ana Pérez",
            servicioNombre = "Corte",
        )
    }

    private fun pendingIntentDe(turnoId: UUID): PendingIntent? = PendingIntent.getBroadcast(
        context,
        0,
        intentRecordatorio(context, turnoId),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
}
