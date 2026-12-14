package com.turnero.app.domain.model

/**
 * Casos de error de negocio de [Bloqueo].
 *
 * Misma forma que [ErrorTurno], [ErrorCliente] y [ErrorServicio]: extiende `Exception` porque
 * es lo que `Result.failure` acepta, y nunca se lanza fuera de la transaccion del repositorio.
 * No lleva texto: la traduccion a `@StringRes` vive en `ui`.
 */
sealed class ErrorBloqueo : Exception() {

    /** El fin no es posterior al inicio: un bloqueo de duracion cero o negativa no existe. */
    data object FinAntesDeInicio : ErrorBloqueo()

    /** Hay un turno en un estado que bloquea el horario dentro del rango pedido. */
    data object SolapaConTurno : ErrorBloqueo()

    /** Hay otro bloqueo vivo dentro del rango pedido. */
    data object SolapaConBloqueo : ErrorBloqueo()

    /** Se edito o elimino un bloqueo que no existe o ya fue liberado. */
    data object NoExiste : ErrorBloqueo()
}
