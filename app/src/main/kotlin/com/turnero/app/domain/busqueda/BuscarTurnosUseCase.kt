package com.turnero.app.domain.busqueda

import com.turnero.app.core.datetime.ClockProvider
import com.turnero.app.core.datetime.ZonaHorariaProvider
import com.turnero.app.core.text.normalizarParaBuscar
import com.turnero.app.domain.model.EstadoTurno
import com.turnero.app.domain.repository.TurnoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Turnos vivos que cumplen el [FiltroTurnos], observados: un alta, una edición o un cambio
 * de estado actualizan el resultado sin volver a buscar.
 *
 * Período, servicio y estados se filtran en SQL. El texto se filtra **acá**, normalizado con
 * [normalizarParaBuscar]: el `LIKE` de SQLite no ignora acentos (ver su KDoc) y "perez" tiene
 * que encontrar a "Pérez".
 */
class BuscarTurnosUseCase @Inject constructor(
    private val repository: TurnoRepository,
    private val clock: ClockProvider,
    private val zona: ZonaHorariaProvider,
) {
    operator fun invoke(filtro: FiltroTurnos): Flow<List<TurnoEncontrado>> {
        val ventana = filtro.periodo.ventana(clock.now(), zona.zona())
        val estados = filtro.estados.ifEmpty { EstadoTurno.entries.toSet() }
        val texto = normalizarParaBuscar(filtro.texto.trim())
        return repository
            .observarBusqueda(ventana.desde, ventana.hasta, filtro.servicioId, estados)
            .map { encontrados ->
                val coincidentes = if (texto.isEmpty()) {
                    encontrados
                } else {
                    encontrados.filter { normalizarParaBuscar(it.clienteNombre).contains(texto) }
                }
                if (filtro.periodo.descendente) coincidentes.reversed() else coincidentes
            }
    }
}
