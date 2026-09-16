package com.carlostamayo.clasealvolante.domain.festivos

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Festivos colombianos. Combina fiestas fijas, fiestas con "ley de lunes festivo"
 * (Ley Emiliani: se trasladan al lunes siguiente si no caen en lunes) y fiestas
 * móviles que dependen de la Pascua.
 *
 * El cálculo se hace por año y se cachea en memoria.
 */
object FestivosColombia {

    private val cache = mutableMapOf<Int, Map<LocalDate, String>>()

    /** Mapa fecha → nombre del festivo para un año. */
    fun festivosDe(anio: Int): Map<LocalDate, String> =
        cache.getOrPut(anio) { calcular(anio) }

    fun esFestivo(fecha: LocalDate): Boolean =
        festivosDe(fecha.year).containsKey(fecha)

    fun nombre(fecha: LocalDate): String? =
        festivosDe(fecha.year)[fecha]

    private fun calcular(anio: Int): Map<LocalDate, String> {
        val pascua = calcularPascua(anio)
        val festivos = mutableMapOf<LocalDate, String>()

        // Fijos
        festivos[LocalDate.of(anio, 1, 1)] = "Año Nuevo"
        festivos[LocalDate.of(anio, 5, 1)] = "Día del Trabajo"
        festivos[LocalDate.of(anio, 7, 20)] = "Día de la Independencia"
        festivos[LocalDate.of(anio, 8, 7)] = "Batalla de Boyacá"
        festivos[LocalDate.of(anio, 12, 8)] = "Inmaculada Concepción"
        festivos[LocalDate.of(anio, 12, 25)] = "Navidad"

        // Fijos asociados a Pascua (no se trasladan)
        festivos[pascua.minusDays(3)] = "Jueves Santo"
        festivos[pascua.minusDays(2)] = "Viernes Santo"

        // Ley Emiliani: se trasladan al lunes siguiente si no caen en lunes
        festivos[trasladarALunes(LocalDate.of(anio, 1, 6))] = "Reyes Magos"
        festivos[trasladarALunes(LocalDate.of(anio, 3, 19))] = "San José"
        festivos[trasladarALunes(pascua.plusDays(43))] = "Ascensión del Señor"
        festivos[trasladarALunes(pascua.plusDays(64))] = "Corpus Christi"
        festivos[trasladarALunes(pascua.plusDays(71))] = "Sagrado Corazón"
        festivos[trasladarALunes(LocalDate.of(anio, 6, 29))] = "San Pedro y San Pablo"
        festivos[trasladarALunes(LocalDate.of(anio, 8, 15))] = "Asunción de la Virgen"
        festivos[trasladarALunes(LocalDate.of(anio, 10, 12))] = "Día de la Raza"
        festivos[trasladarALunes(LocalDate.of(anio, 11, 1))] = "Todos los Santos"
        festivos[trasladarALunes(LocalDate.of(anio, 11, 11))] = "Independencia de Cartagena"

        return festivos.toMap()
    }

    /** Algoritmo Anonymous Gregorian (Meeus/Jones/Butcher) para el Domingo de Pascua. */
    private fun calcularPascua(anio: Int): LocalDate {
        val a = anio % 19
        val b = anio / 100
        val c = anio % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val mes = (h + l - 7 * m + 114) / 31
        val dia = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(anio, mes, dia)
    }

    /** Si la fecha cae en lunes, se queda; si no, salta al siguiente lunes. */
    private fun trasladarALunes(fecha: LocalDate): LocalDate {
        if (fecha.dayOfWeek == DayOfWeek.MONDAY) return fecha
        val diasHastaLunes = (8 - fecha.dayOfWeek.value) % 7
        val saltos = if (diasHastaLunes == 0) 7 else diasHastaLunes
        return fecha.plusDays(saltos.toLong())
    }
}
