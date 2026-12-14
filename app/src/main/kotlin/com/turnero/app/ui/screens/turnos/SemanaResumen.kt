package com.turnero.app.ui.screens.turnos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.turnero.app.R
import com.turnero.app.ui.components.localeActual
import com.turnero.app.domain.model.OcupacionDia
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/**
 * Resumen de la semana: una fila por día con la cantidad de turnos y la ocupación.
 *
 * No es una agenda operable: cada fila es un único target que abre la vista Día.
 */
@Composable
fun SemanaResumen(
    resumen: List<OcupacionDia>,
    hoy: LocalDate,
    contentPadding: PaddingValues,
    onAbrirDia: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatoDia = DateTimeFormatter.ofPattern("EEE d", localeActual())
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(resumen, key = { it.fecha }) { dia ->
            FilaDiaSemana(
                dia = dia,
                esHoy = dia.fecha == hoy,
                titulo = dia.fecha.format(formatoDia),
                onAbrirDia = onAbrirDia,
            )
        }
    }
}

@Composable
private fun FilaDiaSemana(
    dia: OcupacionDia,
    esHoy: Boolean,
    titulo: String,
    onAbrirDia: (LocalDate) -> Unit,
) {
    val descripcion = descripcionDia(dia, esHoy)
    val rotuloAccion = stringResource(R.string.turnos_resumen_abrir_dia)
    Surface(
        color = if (esHoy) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTO_MINIMO_TARGET)
            .clickable(onClickLabel = rotuloAccion) { onAbrirDia(dia.fecha) }
            // Un solo nodo con el texto completo: los hijos se limpian para que TalkBack no
            // lea "lun 14", "3 turnos" y el progreso por separado.
            .semantics(mergeDescendants = true) { contentDescription = descripcion },
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clearAndSetSemantics {},
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = cantidadDeTurnos(dia.turnos),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (dia.tieneBloqueo) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        // Decorativo: el nodo del día ya dice "con bloqueo".
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (dia.cerrado) {
                // Un día cerrado no tiene horas que llenar: una barra vacía diría "libre".
                Text(
                    text = stringResource(R.string.turnos_dia_cerrado),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LinearProgressIndicator(
                    progress = { fraccionOcupada(dia.horasOcupadas, dia.horasDisponibles) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun cantidadDeTurnos(turnos: Int): String = if (turnos == 0) {
    stringResource(R.string.turnos_resumen_sin_turnos)
} else {
    pluralStringResource(R.plurals.turnos_resumen_cantidad, turnos, turnos)
}

/**
 * Descripción hablada de un día del resumen, compartida por semana y mes:
 * "lunes 14 de diciembre, 3 turnos, 5 de 15 horas ocupadas, con bloqueo".
 *
 * La ocupación se dice en palabras: en el mes el color del fondo no puede ser la única señal.
 * El denominador es el de cada día ([OcupacionDia.horasDisponibles]); un día cerrado dice
 * "cerrado" en lugar de las horas.
 */
@Composable
internal fun descripcionDia(dia: OcupacionDia, esHoy: Boolean): String {
    val locale = localeActual()
    val fecha = stringResource(
        R.string.turnos_resumen_fecha_desc,
        dia.fecha.dayOfWeek.getDisplayName(TextStyle.FULL, locale),
        dia.fecha.dayOfMonth,
        dia.fecha.month.getDisplayName(TextStyle.FULL, locale),
    )
    val turnos = cantidadDeTurnos(dia.turnos)
    val base = if (dia.cerrado) {
        stringResource(R.string.turnos_resumen_dia_desc_cerrado, fecha, turnos)
    } else {
        stringResource(
            R.string.turnos_resumen_dia_desc,
            fecha,
            turnos,
            pluralStringResource(
                R.plurals.turnos_resumen_horas_desc,
                dia.horasDisponibles,
                dia.horasOcupadas,
                dia.horasDisponibles,
            ),
        )
    }
    val conBloqueo = if (dia.tieneBloqueo) stringResource(R.string.turnos_resumen_dia_desc_bloqueo, base) else base
    // "Hoy" se marca con color y borde: TalkBack tiene que decirlo en palabras.
    return if (esHoy) stringResource(R.string.turnos_resumen_dia_desc_hoy, conBloqueo) else conBloqueo
}

private fun fraccionOcupada(horas: Int, total: Int): Float =
    if (total <= 0) 0f else (horas.toFloat() / total).coerceIn(0f, 1f)

/** Alto mínimo de un target táctil (Material). */
internal val ALTO_MINIMO_TARGET = 48.dp
