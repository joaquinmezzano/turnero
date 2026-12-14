package com.turnero.app.ui.screens.horarios

import androidx.annotation.StringRes
import com.turnero.app.R
import com.turnero.app.domain.model.ErrorHorario

@StringRes
fun Throwable.aErrorResHorario(): Int = when (this) {
    is ErrorHorario.FinAntesDeInicio -> R.string.error_horario_fin_antes_de_inicio
    is ErrorHorario.FueraDeRango -> R.string.error_horario_fuera_de_rango
    else -> R.string.error_generico
}
