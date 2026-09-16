package com.carlostamayo.clasealvolante.domain.picoyplaca

import java.time.DayOfWeek
import java.time.LocalDate

/** Resultado tipado de la validación de Pico y Placa. */
sealed interface ResultadoPicoYPlaca {
    data object SinRestriccion : ResultadoPicoYPlaca
    data class ConRestriccion(val motivo: String) : ResultadoPicoYPlaca
}

/**
 * Regla configurable por ciudad. Los esquemas de Pico y Placa cambian cada
 * año, por eso se modelan como datos y no se hardcodean en el motor.
 *
 * `digitosRestringidosDiasPares` y `digitosRestringidosDiasImpares` definen
 * los dígitos finales de placa que tienen restricción según el día del mes.
 * Si vuelve a rotar el esquema (cada enero), basta editar estos sets.
 */
data class RestriccionRule(
    val ciudad: String,
    val diasAplicables: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    ),
    // Bogotá tradicionalmente NO restringe motos por dígito de placa.
    val aplicaAMotos: Boolean = false,
    /** Dígitos finales restringidos en días pares del mes (2, 4, 6, ...). */
    val digitosRestringidosDiasPares: Set<Int> = setOf(1, 2, 3, 4, 5),
    /** Dígitos finales restringidos en días impares del mes (1, 3, 5, ...). */
    val digitosRestringidosDiasImpares: Set<Int> = setOf(6, 7, 8, 9, 0)
) {
    fun aplicaEn(fecha: LocalDate): Boolean = fecha.dayOfWeek in diasAplicables

    /** Devuelve el set de dígitos restringidos para un día concreto. */
    fun digitosRestringidos(fecha: LocalDate): Set<Int> =
        if (fecha.dayOfMonth % 2 == 0) digitosRestringidosDiasPares
        else digitosRestringidosDiasImpares
}
