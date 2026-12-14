package com.turnero.app.ui.screens.turnos

import app.cash.turbine.test
import com.turnero.app.R
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.domain.usecase.ActualizarBloqueoUseCase
import com.turnero.app.domain.usecase.CrearBloqueoUseCase
import com.turnero.app.domain.usecase.EliminarBloqueoUseCase
import com.turnero.app.domain.usecase.ObtenerAgendaDiaUseCase
import com.turnero.app.domain.usecase.ObtenerBloqueosDelDiaUseCase
import com.turnero.app.domain.usecase.ObtenerClientesUseCase
import com.turnero.app.domain.usecase.ObtenerHorarioSemanalUseCase
import com.turnero.app.domain.usecase.ObtenerOcupacionUseCase
import com.turnero.app.testing.COLOR_BASE
import com.turnero.app.testing.FECHA_BASE
import com.turnero.app.testing.FakeBloqueoRepository
import com.turnero.app.testing.FakeClienteRepository
import com.turnero.app.testing.FakeClockProvider
import com.turnero.app.testing.FakeHorarioAtencionRepository
import com.turnero.app.testing.FakeTurnoRepository
import com.turnero.app.testing.FakeZonaHorariaProvider
import com.turnero.app.testing.MainDispatcherRule
import com.turnero.app.testing.ZONA_BASE
import com.turnero.app.testing.bloqueo
import com.turnero.app.testing.cliente
import com.turnero.app.testing.instanteDeTurno
import com.turnero.app.testing.turno
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * Hub de turnos.
 *
 * El ViewModel arma la grilla: cada `TurnoConFila` sabe en qué fila arranca (anclaje a la
 * hora exacta) y cuántas celdas ocupa (servicios de más de 60 minutos). El solapamiento no
 * se prueba acá: vive en el repositorio de Room (ver `CrearTurnoUseCaseTest`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TurnosViewModelTest {

    @RegisterExtension
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var turnos: FakeTurnoRepository
    private lateinit var bloqueos: FakeBloqueoRepository
    private lateinit var clientes: FakeClienteRepository
    private lateinit var reloj: FakeClockProvider
    private lateinit var zona: FakeZonaHorariaProvider
    private lateinit var horarios: FakeHorarioAtencionRepository

    @BeforeEach
    fun crearFakes() {
        turnos = FakeTurnoRepository()
        bloqueos = FakeBloqueoRepository()
        clientes = FakeClienteRepository()
        reloj = FakeClockProvider()
        zona = FakeZonaHorariaProvider()
        horarios = FakeHorarioAtencionRepository()
    }

    private fun viewModel(): TurnosViewModel = TurnosViewModel(
        obtenerAgendaDia = ObtenerAgendaDiaUseCase(turnos, zona),
        obtenerBloqueosDelDia = ObtenerBloqueosDelDiaUseCase(bloqueos, zona),
        obtenerClientes = ObtenerClientesUseCase(clientes),
        obtenerOcupacion = ObtenerOcupacionUseCase(turnos, bloqueos, horarios, zona),
        obtenerHorarioSemanal = ObtenerHorarioSemanalUseCase(horarios),
        accionesBloqueo = AccionesBloqueo(
            crear = CrearBloqueoUseCase(bloqueos, reloj, zona),
            actualizar = ActualizarBloqueoUseCase(bloqueos, reloj, zona),
            eliminar = EliminarBloqueoUseCase(bloqueos, reloj),
        ),
        zonaHoraria = zona,
        clock = reloj,
    )

    @Test
    fun `el estado inicial es hoy y con la grilla cargando`() {
        val vm = viewModel()

        assertTrue(vm.uiState.value.cargando)
        assertEquals(
            reloj.instante.atZone(zona.zona()).toLocalDate(),
            vm.uiState.value.fecha,
        )
    }

    @Test
    fun `carga los turnos del dia con su fila y celdas ocupadas`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            val anaId = UUID.randomUUID()
            val corteId = UUID.randomUUID()
            clientes.guardar(cliente(id = anaId, nombre = "Pérez, Ana"))
            // El nombre y el color vienen del JOIN del repositorio, no de un catálogo que el
            // ViewModel consulte: el falso responde el nombre/color proyectado.
            turnos.proyectarServicio(servicioId = corteId, nombre = "Corte", color = COLOR_BASE)
            clientes.emitir(listOf(cliente(id = anaId, nombre = "Pérez, Ana")))
            // 10:00, duración 60 → celda 10:00 (fila 2), 1 celda ocupada.
            val turno10 = turno(
                clienteId = anaId,
                servicioId = corteId,
                inicio = instanteDeTurno(hora = 10),
                duracionMin = 60,
            )
            turnos.guardar(turno10)
            turnos.emitirDelDia(listOf(turno10))
            bloqueos.emitirDelDia(emptyList())

            val vm = viewModel()
            advanceUntilIdle()

            vm.uiState.test {
                val cargado = awaitItem()
                assertEquals(1, cargado.turnos.size)
                val conFila = cargado.turnos.single()
                assertEquals(2, conFila.filaInicio) // 10:00 - 08:00 = 2
                assertEquals(1, conFila.filasOcupadas)
                assertEquals("Pérez, Ana", conFila.clienteNombre)
                assertEquals("Corte", conFila.servicioNombre)
                // B3: el chip se pinta con el color que trae la proyección del servicio
                // (null si el test no registró proyección, que es el caso defensivo).
                assertEquals(COLOR_BASE, conFila.servicioColor)
                // B4: la hora real de inicio y la hora real de fin (10:00 + 60 min).
                assertEquals(LocalTime.of(10, 0), conFila.horaInicio)
                assertEquals(LocalTime.of(11, 0), conFila.horaFin)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `un servicio de mas de una hora ocupa varias celdas`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            val anaId = UUID.randomUUID()
            val colorId = UUID.randomUUID()
            clientes.guardar(cliente(id = anaId))
            turnos.proyectarServicio(servicioId = colorId, nombre = "Coloración")
            clientes.emitir(listOf(cliente(id = anaId)))
            val turno90 = turno(
                clienteId = anaId,
                servicioId = colorId,
                inicio = instanteDeTurno(hora = 10),
                duracionMin = 90,
            )
            turnos.guardar(turno90)
            turnos.emitirDelDia(listOf(turno90))
            bloqueos.emitirDelDia(emptyList())

            val vm = viewModel()
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.turnos.single().filasOcupadas)
        }

    @Test
    fun `ir al dia siguiente recarga la grilla para esa fecha`() =
        runTest(mainDispatcherRule.testDispatcher) {
            bloqueos.emitirDelDia(emptyList())
            val vm = viewModel()
            advanceUntilIdle()
            val fechaOriginal = vm.uiState.value.fecha

            vm.irPeriodoSiguiente()
            advanceUntilIdle()

            assertEquals(fechaOriginal.plusDays(1), vm.uiState.value.fecha)
            assertTrue(vm.uiState.value.turnos.isEmpty())
        }

    @Test
    fun `cambiar de dia cancela la coleccion del dia anterior`() =
        runTest(mainDispatcherRule.testDispatcher) {
            bloqueos.emitirDelDia(emptyList())
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(1, turnos.coleccionesActivas)

            vm.irPeriodoSiguiente()
            advanceUntilIdle()

            // Sin el `cargaJob?.cancel()` del ViewModel, el combine del día anterior
            // seguiría vivo y el contador daría 2.
            assertEquals(1, turnos.coleccionesActivas)
        }

    @Test
    fun `la hora de fin refleja la duracion real del turno`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            val anaId = UUID.randomUUID()
            val corteId = UUID.randomUUID()
            clientes.guardar(cliente(id = anaId))
            turnos.proyectarServicio(servicioId = corteId, nombre = "Corte")
            clientes.emitir(listOf(cliente(id = anaId)))
            val turno30 = turno(
                clienteId = anaId,
                servicioId = corteId,
                inicio = instanteDeTurno(hora = 10),
                duracionMin = 30,
            )
            turnos.guardar(turno30)
            turnos.emitirDelDia(listOf(turno30))
            bloqueos.emitirDelDia(emptyList())

            val vm = viewModel()
            advanceUntilIdle()

            // Un turno corto de 10:00 termina a las 10:30, no a las 11:00: la ficha y el
            // chip muestran la hora real de fin (B4).
            assertEquals(LocalTime.of(10, 0), vm.uiState.value.turnos.single().horaInicio)
            assertEquals(LocalTime.of(10, 30), vm.uiState.value.turnos.single().horaFin)
        }

    @Test
    fun `un error de carga deja la grilla vacia con el cartel de error`() =
        runTest(mainDispatcherRule.testDispatcher) {
            bloqueos.emitirDelDia(emptyList())
            val vm = viewModel()
            advanceUntilIdle()

            // El `catch` del ViewModel es terminal: deja `turnos` vacío para que la grilla
            // no pinte los turnos de ayer bajo la fecha de hoy, y el error vive en
            // `errorCargaRes` hasta que el usuario reintente.
            turnos.fallarLectura(RuntimeException("sqlite"))
            advanceUntilIdle()

            assertTrue(vm.uiState.value.turnos.isEmpty())
            assertEquals(R.string.error_generico, vm.uiState.value.errorCargaRes)
        }

    @Test
    fun `reintentar vuelve a leer la agenda y limpia el error de carga`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            turnos.fallarLectura(RuntimeException("sqlite"))
            bloqueos.emitirDelDia(emptyList())
            val vm = viewModel()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.errorCargaRes != null)

            // Mientras el cartel estaba en pantalla algo cambió; la reintentada lee los
            // turnos nuevos y sale del estado de error. El canal del falso es BUFFERED, así
            // que emitir antes de recollect alcanza.
            val anaId = UUID.randomUUID()
            val corteId = UUID.randomUUID()
            turnos.proyectarServicio(servicioId = corteId, nombre = "Corte")
            val turno10 = turno(
                clienteId = anaId,
                servicioId = corteId,
                inicio = instanteDeTurno(hora = 10),
                duracionMin = 60,
            )
            turnos.guardar(turno10)
            // El `combine` exige que ambos flujos emitan para aparear: sin el catálogo la
            // reintentada no tendría qué pintar aunque la agenda sí tuviera turnos.
            clientes.emitir(listOf(cliente(id = anaId, nombre = "Pérez, Ana")))
            turnos.emitirDelDia(listOf(turno10))
            bloqueos.emitirDelDia(emptyList())

            vm.reintentar()
            advanceUntilIdle()

            assertEquals(null, vm.uiState.value.errorCargaRes)
            assertEquals(1, vm.uiState.value.turnos.size)
            assertEquals("Corte", vm.uiState.value.turnos.single().servicioNombre)
        }

    @Test
    fun `un bloqueo se recorta a la ventana visible de la grilla`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(
                        inicio = instanteDeTurno(hora = 10),
                        fin = instanteDeTurno(hora = 12),
                        motivo = "Feriado",
                    ),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            val conFila = vm.uiState.value.bloqueos.single()
            assertEquals(2, conFila.filaInicio)
            assertEquals(2, conFila.filasOcupadas)
            assertEquals(LocalTime.of(10, 0), conFila.horaInicio)
            assertEquals(LocalTime.of(12, 0), conFila.horaFin)
        }

    @Test
    fun `un bloqueo que empezo ayer arranca en la fila cero del dia visible`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(
                        inicio = instanteDeTurno(hora = 20, dia = 15),
                        fin = instanteDeTurno(hora = 9),
                    ),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            val conFila = vm.uiState.value.bloqueos.single()
            assertEquals(0, conFila.filaInicio)
            assertEquals(1, conFila.filasOcupadas)
            // El rango completo se conserva para el diálogo, aunque la grilla lo recorte.
            assertEquals(FECHA_BASE.minusDays(1), conFila.fechaInicio)
            assertEquals(LocalTime.of(20, 0), conFila.horaInicio)
        }

    @Test
    fun `un bloqueo que termina antes de las ocho no ocupa ninguna fila`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(
                        inicio = instanteDeTurno(hora = 6),
                        fin = instanteDeTurno(hora = 8),
                    ),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            assertTrue(vm.uiState.value.bloqueos.isEmpty())
        }

    @Test
    fun `la proxima hora libre salta turnos y bloqueos`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            val turno10 = turno(inicio = instanteDeTurno(hora = 10), duracionMin = 60)
            turnos.emitirDelDia(listOf(turno10))
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(
                        inicio = instanteDeTurno(hora = 11),
                        fin = instanteDeTurno(hora = 12),
                    ),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            assertEquals(LocalTime.of(8, 0), vm.uiState.value.proximaHoraLibre)
        }

    @Test
    fun `la proxima hora libre no propone una hora que ya paso`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 10)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(emptyList())

            val vm = viewModel()
            advanceUntilIdle()

            assertEquals(LocalTime.of(10, 0), vm.uiState.value.proximaHoraLibre)
        }

    @Test
    fun `sin horas libres la proxima hora libre es null`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            // Un bloqueo de 08:00 a 23:00 tapa la ventana entera.
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(
                        inicio = instanteDeTurno(hora = 8),
                        fin = instanteDeTurno(hora = 23),
                    ),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            assertEquals(null, vm.uiState.value.proximaHoraLibre)
        }

    @Test
    fun `en un dia pasado la proxima hora libre es null`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.irPeriodoAnterior()
            agendaVacia()
            advanceUntilIdle()

            // Ayer no tiene ninguna hora futura: el FAB queda deshabilitado.
            assertEquals(FECHA_BASE.minusDays(1), vm.uiState.value.fecha)
            assertEquals(null, vm.uiState.value.proximaHoraLibre)
        }

    @Test
    fun `un bloqueo que termina manana llega hasta la ultima fila`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(
                        inicio = instanteDeTurno(hora = 20),
                        fin = instanteDeTurno(hora = 10, dia = FECHA_BASE.dayOfMonth + 1),
                    ),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            val conFila = vm.uiState.value.bloqueos.single()
            // 20:00 es la fila 12; recortado a las 23:00 ocupa 20, 21 y 22: hasta la última.
            assertEquals(12, conFila.filaInicio)
            assertEquals(3, conFila.filasOcupadas)
            // El diálogo ve el rango completo, no el recorte.
            assertEquals(FECHA_BASE.plusDays(1), conFila.fechaFin)
            assertEquals(LocalTime.of(10, 0), conFila.horaFin)
        }

    @Test
    fun `una nueva emision de bloqueos refresca la grilla y la proxima hora libre`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(LocalTime.of(8, 0), vm.uiState.value.proximaHoraLibre)

            bloqueos.emitirDelDia(
                listOf(bloqueo(inicio = instanteDeTurno(hora = 8), fin = instanteDeTurno(hora = 10))),
            )
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.bloqueos.size)
            assertEquals(LocalTime.of(10, 0), vm.uiState.value.proximaHoraLibre)
        }

    @Test
    fun `guardar un bloqueo nuevo lo crea y cierra el dialogo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.abrirNuevoBloqueo(LocalTime.of(15, 0))
            vm.guardarBloqueo(FECHA_BASE, LocalTime.of(15, 0), FECHA_BASE, LocalTime.of(16, 0), "Capacitación")
            advanceUntilIdle()

            assertEquals("Capacitación", bloqueos.vivos().single().motivo)
            assertNull(vm.uiState.value.dialogo)
        }

    @Test
    fun `un error al guardar deja el dialogo abierto con el error inline`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            bloqueos.falloCrear = ErrorBloqueo.SolapaConTurno
            val vm = viewModel()
            advanceUntilIdle()

            vm.abrirNuevoBloqueo(LocalTime.of(15, 0))
            vm.guardarBloqueo(FECHA_BASE, LocalTime.of(15, 0), FECHA_BASE, LocalTime.of(16, 0), null)
            advanceUntilIdle()

            // Cerrar y perder lo cargado por un solapamiento sería el peor final del flujo.
            val dialogo = vm.uiState.value.dialogo
            assertTrue(dialogo is DialogoBloqueo.Nuevo)
            assertEquals(R.string.error_bloqueo_solapa_con_turno, dialogo?.errorRes)
            assertFalse(dialogo!!.guardando)
        }

    @Test
    fun `un doble toque en guardar crea un solo bloqueo y no reabre el dialogo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.abrirNuevoBloqueo(LocalTime.of(15, 0))
            vm.guardarBloqueo(FECHA_BASE, LocalTime.of(15, 0), FECHA_BASE, LocalTime.of(16, 0), null)
            assertTrue(vm.uiState.value.dialogo!!.guardando)
            vm.guardarBloqueo(FECHA_BASE, LocalTime.of(15, 0), FECHA_BASE, LocalTime.of(16, 0), null)
            advanceUntilIdle()

            // Sin la guarda, la segunda escritura chocaría contra el bloqueo recién creado y
            // reabriría el diálogo con un `SolapaConBloqueo` falso.
            assertEquals(1, bloqueos.llamadas.count { it == "crear" })
            assertNull(vm.uiState.value.dialogo)
        }

    @Test
    fun `mientras guarda el dialogo no se descarta`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            bloqueos.falloCrear = ErrorBloqueo.SolapaConBloqueo
            val vm = viewModel()
            advanceUntilIdle()

            vm.abrirNuevoBloqueo(LocalTime.of(15, 0))
            vm.guardarBloqueo(FECHA_BASE, LocalTime.of(15, 0), FECHA_BASE, LocalTime.of(16, 0), null)
            vm.descartarDialogo()
            advanceUntilIdle()

            // Si se hubiera cerrado, el error de la escritura en curso se perdería en silencio.
            assertEquals(R.string.error_bloqueo_solapa_con_bloqueo, vm.uiState.value.dialogo?.errorRes)

            vm.descartarDialogo()
            assertNull(vm.uiState.value.dialogo)
        }

    @Test
    fun `eliminar desde el dialogo de edicion da de baja el bloqueo y lo cierra`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            val existente = bloqueo(inicio = instanteDeTurno(hora = 10), fin = instanteDeTurno(hora = 11))
            bloqueos.guardar(existente)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(listOf(existente))
            val vm = viewModel()
            advanceUntilIdle()

            vm.abrirEdicionBloqueo(vm.uiState.value.bloqueos.single())
            vm.eliminarBloqueo()
            advanceUntilIdle()

            assertTrue(bloqueos.vivos().isEmpty())
            assertNull(vm.uiState.value.dialogo)
        }

    // ---------------------------------------------------------------- semana y mes

    @Test
    fun `cambiar a semana pide de lunes a domingo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            // Miércoles 18/03: la semana es del lunes 16 al domingo 22.
            reloj.instante = instanteDeTurno(hora = 10, dia = 18)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarVista(VistaAgenda.SEMANA)
            resumenVacio()
            advanceUntilIdle()

            val esperado = inicioDe(LocalDate.of(2026, 3, 16)) to inicioDe(LocalDate.of(2026, 3, 23))
            assertEquals(esperado, turnos.rangos.last())
            assertEquals(esperado, bloqueos.rangos.last())
            val estado = vm.uiState.value
            assertEquals(VistaAgenda.SEMANA, estado.vista)
            assertEquals((16..22).map { LocalDate.of(2026, 3, it) }, estado.resumen.map { it.fecha })
            assertFalse(estado.cargando)
        }

    @Test
    fun `cambiar a mes pide del primero al ultimo dia`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 10, dia = 18)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarVista(VistaAgenda.MES)
            resumenVacio()
            advanceUntilIdle()

            assertEquals(
                inicioDe(LocalDate.of(2026, 3, 1)) to inicioDe(LocalDate.of(2026, 4, 1)),
                turnos.rangos.last(),
            )
            assertEquals(31, vm.uiState.value.resumen.size)
            // La fecha ancla se conserva al cambiar de vista.
            assertEquals(LocalDate.of(2026, 3, 18), vm.uiState.value.fecha)
        }

    @Test
    fun `las flechas mueven un dia, una semana o un mes segun la vista`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 10, dia = 18)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.irPeriodoSiguiente()
            assertEquals(LocalDate.of(2026, 3, 19), vm.uiState.value.fecha)

            vm.cambiarVista(VistaAgenda.SEMANA)
            vm.irPeriodoSiguiente()
            assertEquals(LocalDate.of(2026, 3, 26), vm.uiState.value.fecha)
            vm.irPeriodoAnterior()
            assertEquals(LocalDate.of(2026, 3, 19), vm.uiState.value.fecha)

            vm.cambiarVista(VistaAgenda.MES)
            vm.irPeriodoAnterior()
            assertEquals(LocalDate.of(2026, 2, 19), vm.uiState.value.fecha)
        }

    @Test
    fun `el mes siguiente al 31 de enero es febrero`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 10, dia = 31, mes = 1)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()
            vm.cambiarVista(VistaAgenda.MES)

            vm.irPeriodoSiguiente()
            resumenVacio()
            advanceUntilIdle()

            assertEquals(LocalDate.of(2026, 2, 28), vm.uiState.value.fecha)
            assertEquals(
                inicioDe(LocalDate.of(2026, 2, 1)) to inicioDe(LocalDate.of(2026, 3, 1)),
                turnos.rangos.last(),
            )
            assertEquals(28, vm.uiState.value.resumen.size)
        }

    @Test
    fun `abrir un dia desde el resumen guarda el origen y volver lo restaura con la misma fecha`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 10, dia = 18)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()
            vm.cambiarVista(VistaAgenda.SEMANA)
            resumenVacio()
            advanceUntilIdle()

            vm.abrirDia(LocalDate.of(2026, 3, 20))
            agendaVacia()
            advanceUntilIdle()

            assertEquals(VistaAgenda.DIA, vm.uiState.value.vista)
            assertEquals(VistaAgenda.SEMANA, vm.uiState.value.vistaOrigen)
            assertEquals(LocalDate.of(2026, 3, 20), vm.uiState.value.fecha)
            assertTrue(vm.uiState.value.resumen.isEmpty())

            vm.volverAlResumen()
            resumenVacio()
            advanceUntilIdle()

            assertEquals(VistaAgenda.SEMANA, vm.uiState.value.vista)
            assertNull(vm.uiState.value.vistaOrigen)
            assertEquals(LocalDate.of(2026, 3, 20), vm.uiState.value.fecha)
            assertEquals(7, vm.uiState.value.resumen.size)
        }

    @Test
    fun `volver al resumen sin origen no hace nada`() =
        runTest(mainDispatcherRule.testDispatcher) {
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()

            vm.volverAlResumen()

            assertEquals(VistaAgenda.DIA, vm.uiState.value.vista)
            assertFalse(vm.uiState.value.cargando)
        }

    @Test
    fun `cambiar de vista cancela la coleccion anterior`() =
        runTest(mainDispatcherRule.testDispatcher) {
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(1, turnos.coleccionesActivas)
            assertEquals(1, bloqueos.coleccionesActivas)

            vm.cambiarVista(VistaAgenda.SEMANA)
            resumenVacio()
            advanceUntilIdle()

            // Sin el `cargaJob?.cancel()`, la agenda del día seguiría viva junto al resumen.
            assertEquals(1, turnos.coleccionesActivas)
            assertEquals(1, bloqueos.coleccionesActivas)

            vm.cambiarVista(VistaAgenda.MES)
            resumenVacio()
            advanceUntilIdle()

            assertEquals(1, turnos.coleccionesActivas)
            assertEquals(1, bloqueos.coleccionesActivas)
        }

    @Test
    fun `un error en el resumen deja el cartel y el resumen vacio`() =
        runTest(mainDispatcherRule.testDispatcher) {
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()
            vm.cambiarVista(VistaAgenda.SEMANA)
            resumenVacio()
            advanceUntilIdle()
            assertEquals(7, vm.uiState.value.resumen.size)

            turnos.fallarLectura(RuntimeException("sqlite"))
            advanceUntilIdle()

            // Un resumen vacío sin error afirmaría "semana libre".
            assertTrue(vm.uiState.value.resumen.isEmpty())
            assertEquals(R.string.error_generico, vm.uiState.value.errorCargaRes)

            resumenVacio()
            vm.reintentar()
            advanceUntilIdle()

            assertNull(vm.uiState.value.errorCargaRes)
            assertEquals(7, vm.uiState.value.resumen.size)
        }

    @Test
    fun `salir de la vista dia descarta el dialogo de bloqueo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            reloj.instante = instanteDeTurno(hora = 8)
            agendaVacia()
            val vm = viewModel()
            advanceUntilIdle()
            vm.abrirNuevoBloqueo(LocalTime.of(15, 0))

            vm.cambiarVista(VistaAgenda.SEMANA)

            assertNull(vm.uiState.value.dialogo)
        }

    @Test
    fun `la proxima hora libre no cambia con la regla de ocupacion compartida`() =
        runTest(mainDispatcherRule.testDispatcher) {
            // No regresión: `proximaHoraLibre` pasó a usar `filasOcupadas` de `domain`.
            // 08:00 de 120 min tapa 08 y 09, el bloqueo tapa 10, el cancelado de las 11 no
            // tapa nada y el bloqueo que viene de ayer termina antes de la ventana.
            reloj.instante = instanteDeTurno(hora = 7)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(
                listOf(
                    turno(inicio = instanteDeTurno(hora = 8), duracionMin = 120),
                    turno(inicio = instanteDeTurno(hora = 11), duracionMin = 60, estado = EstadoTurno.CANCELADO),
                ),
            )
            bloqueos.emitirDelDia(
                listOf(
                    bloqueo(inicio = instanteDeTurno(hora = 22, dia = 15), fin = instanteDeTurno(hora = 8)),
                    bloqueo(inicio = instanteDeTurno(hora = 10), fin = instanteDeTurno(hora = 11)),
                ),
            )

            val vm = viewModel()
            advanceUntilIdle()

            assertEquals(LocalTime.of(11, 0), vm.uiState.value.proximaHoraLibre)
        }

    private suspend fun resumenVacio() {
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())
    }

    private fun inicioDe(fecha: LocalDate) = fecha.atStartOfDay(ZONA_BASE).toInstant()

    private suspend fun agendaVacia() {
        clientes.emitir(emptyList())
        turnos.emitirDelDia(emptyList())
        bloqueos.emitirDelDia(emptyList())
    }

    // ------------------------------------------------------------------ horario de atención (Slice 6)

    /** Día visible = FECHA_BASE (lunes) a las 08:00, con la agenda vacía. */
    private suspend fun lunesVacio(vararg delDia: com.turnero.app.domain.model.Turno) {
        reloj.instante = instanteDeTurno(hora = 8)
        clientes.emitir(emptyList())
        turnos.emitirDelDia(delDia.toList())
        bloqueos.emitirDelDia(emptyList())
    }

    @Test
    fun `sin horario la grilla es la de 08 a 22 de siempre`() = runTest(mainDispatcherRule.testDispatcher) {
        lunesVacio()

        val vm = viewModel()
        advanceUntilIdle()

        val estado = vm.uiState.value
        assertEquals(LocalTime.of(8, 0), estado.horaInicioGrilla)
        assertEquals(15, estado.totalFilas)
        assertTrue(estado.filasFueraDeHorario.isEmpty())
        assertFalse(estado.cerrado)
    }

    @Test
    fun `las filas salen de la ventana del dia`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 13)
        lunesVacio()

        val vm = viewModel()
        advanceUntilIdle()

        val estado = vm.uiState.value
        assertEquals(LocalTime.of(9, 0), estado.horaInicioGrilla)
        assertEquals(4, estado.totalFilas)
        assertEquals(LocalTime.of(9, 0), estado.proximaHoraLibre)
    }

    @Test
    fun `un turno fuera del horario agrega su hora a la grilla, fuera de horario`() =
        runTest(mainDispatcherRule.testDispatcher) {
            horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 13)
            lunesVacio(turno(inicio = instanteDeTurno(hora = 15), duracionMin = 60))

            val vm = viewModel()
            advanceUntilIdle()

            val estado = vm.uiState.value
            // 09..15: la ventana (09-12) más 13, 14 y 15 fuera de horario.
            assertEquals(7, estado.totalFilas)
            assertEquals(setOf(4, 5, 6), estado.filasFueraDeHorario)
            assertEquals(6, estado.turnos.single().filaInicio)
        }

    @Test
    fun `un dia cerrado sin turnos queda sin filas y con el cartel de cerrado`() =
        runTest(mainDispatcherRule.testDispatcher) {
            horarios.cerrar(DayOfWeek.MONDAY)
            lunesVacio()

            val vm = viewModel()
            advanceUntilIdle()

            val estado = vm.uiState.value
            assertTrue(estado.cerrado)
            assertEquals(0, estado.totalFilas)
            assertTrue(estado.turnos.isEmpty())
            assertNull(estado.proximaHoraLibre)
        }

    @Test
    fun `un dia cerrado con un turno sigue mostrandolo`() = runTest(mainDispatcherRule.testDispatcher) {
        horarios.cerrar(DayOfWeek.MONDAY)
        lunesVacio(turno(inicio = instanteDeTurno(hora = 10), duracionMin = 60))

        val vm = viewModel()
        advanceUntilIdle()

        val estado = vm.uiState.value
        assertTrue(estado.cerrado)
        assertEquals(1, estado.turnos.size)
        assertEquals(setOf(0), estado.filasFueraDeHorario)
        assertNull(estado.proximaHoraLibre)
    }

    @Test
    fun `cambiar el horario redibuja la grilla del dia`() = runTest(mainDispatcherRule.testDispatcher) {
        lunesVacio()
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(15, vm.uiState.value.totalFilas)

        horarios.abrir(DayOfWeek.MONDAY, desde = 10, hasta = 12)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.totalFilas)
        assertEquals(LocalTime.of(10, 0), vm.uiState.value.horaInicioGrilla)
    }

    @Test
    fun `el resumen de la semana usa las horas disponibles de cada dia`() =
        runTest(mainDispatcherRule.testDispatcher) {
            horarios.abrir(DayOfWeek.MONDAY, desde = 9, hasta = 13)
            horarios.cerrar(DayOfWeek.SUNDAY)
            reloj.instante = instanteDeTurno(hora = 8)
            clientes.emitir(emptyList())
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(emptyList())
            val vm = viewModel()
            advanceUntilIdle()

            vm.cambiarVista(VistaAgenda.SEMANA)
            turnos.emitirDelDia(emptyList())
            bloqueos.emitirDelDia(emptyList())
            advanceUntilIdle()

            val resumen = vm.uiState.value.resumen
            assertEquals(4, resumen.first().horasDisponibles)
            assertTrue(resumen.last().cerrado)
        }
}
