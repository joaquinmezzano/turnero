package com.turnero.app.ui.screens.turnos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.turnero.app.R
import com.turnero.app.ui.components.localeActual
import com.turnero.app.domain.model.OcupacionDia
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/**
 * Semanas (lunes a domingo) que cubren [mes], incluidos los días de relleno de los meses
 * vecinos. Son 4 a 6 filas de 7 fechas.
 *
 * Pura y sin Android: es la parte del calendario que se testea en JVM.
 */
fun semanasDelMes(mes: YearMonth): List<List<LocalDate>> {
    val primero = mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val ultimo = mes.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    return generateSequence(primero) { it.plusDays(1) }
        .takeWhile { !it.isAfter(ultimo) }
        .chunked(DIAS_SEMANA)
        .toList()
}

/** Nivel de ocupación de una celda del mes. */
enum class NivelOcupacion { LIBRE, BAJA, MEDIA, LLENA }

/**
 * Nivel según la **fracción** ocupada de las horas disponibles de ese día: hasta un tercio es
 * baja, hasta dos tercios media, y más es llena. Con la ventana de 15 horas da los mismos
 * cortes que los umbrales fijos 5/10 del Slice 5; con un día de 4 horas, 2 ocupadas ya es media.
 *
 * Sin horas disponibles (día cerrado) el nivel es [NivelOcupacion.LIBRE]: la celda del mes
 * lo pinta aparte como cerrado.
 */
fun nivelOcupacion(horasOcupadas: Int, horasDisponibles: Int): NivelOcupacion = when {
    horasOcupadas <= 0 || horasDisponibles <= 0 -> NivelOcupacion.LIBRE
    horasOcupadas * TERCIOS <= horasDisponibles -> NivelOcupacion.BAJA
    horasOcupadas * TERCIOS <= horasDisponibles * 2 -> NivelOcupacion.MEDIA
    else -> NivelOcupacion.LLENA
}

/**
 * Calendario del mes: 7 columnas por 4 a 6 filas, con un fondo de 4 niveles por ocupación.
 *
 * No es lazy: son 42 celdas como máximo. Cada día del mes es un único target que abre la
 * vista Día; los días de relleno se pintan atenuados, sin indicador y sin target.
 */
@Composable
fun MesCalendario(
    fecha: LocalDate,
    resumen: List<OcupacionDia>,
    hoy: LocalDate,
    contentPadding: PaddingValues,
    onAbrirDia: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mes = YearMonth.from(fecha)
    val semanas = remember(mes) { semanasDelMes(mes) }
    val porFecha = remember(resumen) { resumen.associateBy { it.fecha } }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EncabezadoDias()
        semanas.forEach { semana ->
            key(semana.first()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    semana.forEach { dia ->
                        val ocupacion = porFecha[dia]
                        val celdaModifier = Modifier.weight(1f)
                        if (YearMonth.from(dia) == mes && ocupacion != null) {
                            CeldaDelMes(
                                dia = ocupacion,
                                esHoy = dia == hoy,
                                onAbrirDia = onAbrirDia,
                                modifier = celdaModifier,
                            )
                        } else {
                            CeldaRelleno(dia = dia, modifier = celdaModifier)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EncabezadoDias() {
    val locale = localeActual()
    // Encabezado visual: TalkBack ya oye el nombre del día en cada celda.
    Row(modifier = Modifier.clearAndSetSemantics {}) {
        DIAS_DESDE_LUNES.forEach { dia ->
            Text(
                text = dia.getDisplayName(TextStyle.NARROW, locale),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CeldaDelMes(
    dia: OcupacionDia,
    esHoy: Boolean,
    onAbrirDia: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colores = MaterialTheme.colorScheme
    val nivel = nivelOcupacion(dia.horasOcupadas, dia.horasDisponibles)
    val fondo = when {
        // Cerrado: sin nivel de ocupación, fondo atenuado. La descripción dice "cerrado".
        dia.cerrado -> colores.surfaceVariant
        else -> fondoDeNivel(nivel)
    }
    val contenido = when {
        dia.cerrado -> colores.onSurfaceVariant
        nivel == NivelOcupacion.LLENA -> colores.onPrimary
        else -> colores.onSurface
    }
    val descripcion = descripcionDia(dia, esHoy)
    val rotuloAccion = stringResource(R.string.turnos_resumen_abrir_dia)
    Box(
        modifier = modifier
            .heightIn(min = ALTO_MINIMO_TARGET)
            .background(fondo, MaterialTheme.shapes.small)
            .then(
                if (esHoy) Modifier.border(2.dp, colores.primary, MaterialTheme.shapes.small) else Modifier,
            )
            .clickable(onClickLabel = rotuloAccion) { onAbrirDia(dia.fecha) }
            .semantics(mergeDescendants = true) { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(vertical = 6.dp)
                .clearAndSetSemantics {},
        ) {
            Text(
                text = dia.fecha.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = contenido,
            )
            Spacer(Modifier.height(2.dp))
            PuntoBloqueo(visible = dia.tieneBloqueo, color = contenido)
        }
    }
}

@Composable
private fun fondoDeNivel(nivel: NivelOcupacion): Color {
    val colores = MaterialTheme.colorScheme
    return when (nivel) {
        NivelOcupacion.LIBRE -> colores.surface
        NivelOcupacion.BAJA -> colores.primary.copy(alpha = ALFA_BAJA).compositeOver(colores.surface)
        NivelOcupacion.MEDIA -> colores.primary.copy(alpha = ALFA_MEDIA).compositeOver(colores.surface)
        NivelOcupacion.LLENA -> colores.primary.copy(alpha = ALFA_LLENA).compositeOver(colores.surface)
    }
}

/** Punto que marca un bloqueo. Ocupa lugar aunque no se vea, para alinear los números. */
@Composable
private fun PuntoBloqueo(visible: Boolean, color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .then(if (visible) Modifier.background(color, CircleShape) else Modifier),
    )
}

@Composable
private fun CeldaRelleno(dia: LocalDate, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = ALTO_MINIMO_TARGET)
            // Fuera del árbol de accesibilidad: no son días del mes visible.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = dia.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = ALFA_RELLENO),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

private val DIAS_DESDE_LUNES = DayOfWeek.entries
private const val TERCIOS = 3
private const val ALFA_BAJA = 0.20f
private const val ALFA_MEDIA = 0.45f
// 0.85 y no 0.75: con `onPrimary` sobre el primario claro, 0.75 quedaba en ~4.0:1 (< 4.5:1).
private const val ALFA_LLENA = 0.85f
private const val ALFA_RELLENO = 0.38f
