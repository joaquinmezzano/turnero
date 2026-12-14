package com.turnero.app.domain.model

/**
 * Casos de error de negocio de [HorarioAtencion].
 *
 * Misma forma que [ErrorTurno] y [ErrorBloqueo]: extiende `Exception` porque es lo que
 * `Result.failure` acepta, y no lleva texto: la traducción a `@StringRes` vive en `ui`.
 */
sealed class ErrorHorario : Exception() {

    /** El cierre no es posterior a la apertura. */
    data object FinAntesDeInicio : ErrorHorario()

    /**
     * Una hora cae fuera de [HORA_MINIMA_HORARIO]–[HORA_MAXIMA_HORARIO] o no es en punto.
     */
    data object FueraDeRango : ErrorHorario()
}
