package com.turnero.app.ui.screens.turnos

import java.time.LocalTime

/**
 * Celda ya resuelta de la grilla de horas agendables.
 *
 * Una celda `libre` ocupa una sola fila; una `ocupada` puede abarcar varias (un turno de
 * 90 minutos cubre dos celdas consecutivas) y puede contener **más de un turno**: los
 * `AUSENTE`/`CANCELADO` liberan el horario pero su tarjeta sigue visible, así que dos
 * turnos pueden compartir fila y la grilla los pinta juntos.
 *
 * `bloqueos` son segmentos del mismo bloqueo, recortados en cada inicio de ocupante (ver
 * [construirGrilla]). Un segmento no es un bloqueo distinto: comparte el `Bloqueo` de
 * dominio, así que tocar cualquiera abre la edición completa.
 */
data class CeldaGrilla(
    val fila: Int,
    val hora: LocalTime,
    val turnos: List<TurnoConFila>,
    val bloqueos: List<BloqueoConFila> = emptyList(),
    val filasOcupadas: Int,
) {
    val libre: Boolean get() = turnos.isEmpty() && bloqueos.isEmpty()
}

/**
 * Fusiona turnos y bloqueos del día en las celdas de la grilla, **sin inventar filas**.
 *
 * El bug que esto reemplaza pintaba una celda por índice y buscaba el turno que arranca en
 * cada uno: un turno de varias celdas dejaba huérfanas las filas que cubría, y cada una
 * salía como "libre" (tappable, con la hora ya ocupada). Acá se avanza por filas de verdad:
 * cuando una celda tiene ocupante, se salta lo que su altura cubre, y las filas cubiertas
 * no existen en la lista — no hay forma de que se ofrezcan como libres.
 *
 * La altura se acota por el próximo ocupante que arranca más adelante y por el fin de la
 * grilla. Sin ese corte, una tarjeta que cubre varias filas se tragaría el inicio de un
 * turno `AUSENTE`/`CANCELADO` que vive dentro del bloqueo; la tarjeta se encoge a su fila
 * de inicio en vez de pisar a la otra, y el total de filas sigue siendo exactamente
 * [totalFilas].
 *
 * **Segmentación de bloqueos.** Un bloqueo puede convivir con turnos que no bloquean el
 * horario. Cada vez que arranca un turno dentro del bloqueo, el bloqueo se parte en dos
 * segmentos: el primero termina en la fila anterior y el segundo arranca con el turno. Sin
 * la segmentación, la tarjeta del bloqueo desaparecería de las filas siguientes aunque
 * siguiera vigente.
 *
 * Pura y sin Android a propósito: es la parte de la grilla que se testea en JVM.
 */
fun construirGrilla(
    turnos: List<TurnoConFila>,
    bloqueos: List<BloqueoConFila> = emptyList(),
    totalFilas: Int = 15,
    horaInicio: LocalTime = LocalTime.of(8, 0),
): List<CeldaGrilla> {
    val turnosPorFila = turnos
        .groupBy { it.filaInicio.coerceIn(0, totalFilas - 1) }
        .mapValues { (_, enFila) -> enFila.sortedWith(COMPARADOR_TURNO) }

    val segmentos = segmentarBloqueos(turnos, bloqueos, totalFilas)
        .groupBy { it.filaInicio }

    val filasConInicio = (turnosPorFila.keys + segmentos.keys).toSet()

    val celdas = mutableListOf<CeldaGrilla>()
    var fila = 0
    while (fila < totalFilas) {
        val hora = horaInicio.plusHours(fila.toLong())
        val turnosEnFila = turnosPorFila[fila].orEmpty()
        val bloqueosEnFila = segmentos[fila].orEmpty()
        if (turnosEnFila.isEmpty() && bloqueosEnFila.isEmpty()) {
            celdas += CeldaGrilla(fila, hora, emptyList(), emptyList(), filasOcupadas = 1)
            fila += 1
            continue
        }
        val siguienteInicio = filasConInicio.filter { it > fila }.minOrNull() ?: totalFilas
        val alturaDeseada = maxOf(
            turnosEnFila.maxOfOrNull { it.filasOcupadas } ?: 0,
            bloqueosEnFila.maxOfOrNull { it.filasOcupadas } ?: 0,
        ).coerceAtLeast(1)
        val altura = alturaDeseada
            .coerceAtMost(siguienteInicio - fila)
            .coerceAtMost(totalFilas - fila)
        celdas += CeldaGrilla(fila, hora, turnosEnFila, bloqueosEnFila, filasOcupadas = altura)
        fila += altura
    }
    return celdas
}

/**
 * Parte cada bloqueo en el inicio de cada turno que cae estrictamente dentro de su rango.
 *
 * Los cortes son las filas donde arranca un turno, sin importar el estado: un turno
 * `CANCELADO` sigue visible y necesita su propia celda. El último corte es el fin del
 * bloqueo, ya recortado a la ventana.
 */
private fun segmentarBloqueos(
    turnos: List<TurnoConFila>,
    bloqueos: List<BloqueoConFila>,
    totalFilas: Int,
): List<BloqueoConFila> {
    val iniciosDeTurnos = turnos.map { it.filaInicio }.distinct()
    val resultado = mutableListOf<BloqueoConFila>()
    bloqueos.forEach { bloqueo ->
        val inicio = bloqueo.filaInicio.coerceIn(0, totalFilas)
        val fin = (bloqueo.filaInicio + bloqueo.filasOcupadas).coerceIn(0, totalFilas)
        if (fin <= inicio) return@forEach
        val cortes = iniciosDeTurnos
            .filter { it > inicio && it < fin }
            .sorted() + fin
        var desde = inicio
        cortes.forEach { hasta ->
            if (hasta > desde) {
                resultado += bloqueo.copy(filaInicio = desde, filasOcupadas = hasta - desde)
                desde = hasta
            }
        }
    }
    return resultado
}

/** Orden estable dentro de una celda compartida: por hora de inicio y, al empatar, por id. */
private val COMPARADOR_TURNO =
    compareBy<TurnoConFila>({ it.turno.inicio }, { it.turno.id })
