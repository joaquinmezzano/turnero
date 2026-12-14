package com.turnero.app.ui.screens.turnos

import androidx.annotation.StringRes
import com.turnero.app.R
import com.turnero.app.domain.model.ErrorBloqueo
import com.turnero.app.domain.model.ErrorTurno

@StringRes
fun Throwable.aErrorResTurno(): Int = when (this) {
    is ErrorTurno.SinServicio -> R.string.error_turno_sin_servicio
    is ErrorTurno.SinCliente -> R.string.error_turno_sin_cliente
    is ErrorTurno.Solapamiento -> R.string.error_turno_solapamiento
    is ErrorTurno.HorarioBloqueado -> R.string.error_turno_horario_bloqueado
    is ErrorTurno.EnElPasado -> R.string.error_turno_en_el_pasado
    is ErrorTurno.FueraDeVentana -> R.string.error_turno_fuera_de_ventana
    is ErrorTurno.DiaCerrado -> R.string.error_turno_dia_cerrado
    is ErrorTurno.TransicionInvalida -> R.string.error_turno_transicion_invalida
    is ErrorTurno.NoExiste -> R.string.error_turno_no_existe
    else -> R.string.error_generico
}

@StringRes
fun Throwable.aErrorResBloqueo(): Int = when (this) {
    is ErrorBloqueo.FinAntesDeInicio -> R.string.error_bloqueo_fin_antes_de_inicio
    is ErrorBloqueo.SolapaConTurno -> R.string.error_bloqueo_solapa_con_turno
    is ErrorBloqueo.SolapaConBloqueo -> R.string.error_bloqueo_solapa_con_bloqueo
    is ErrorBloqueo.NoExiste -> R.string.error_bloqueo_no_existe
    else -> R.string.error_generico
}
