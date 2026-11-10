package com.carlostamayo.clasealvolante.domain.agenda

import java.time.LocalTime

/**
 * Agenda por bloques: en vez de ofrecer horas de reloj, cada rato libre de la
 * franja se parte en bloques del largo de la reserva mínima, uno detrás de
 * otro desde que arranca el rato.
 *
 * Con mínimo 2 clases de 45 min, sin margen y franja de 7:00 a 1:00 quedan
 * 7:00–8:30, 8:30–10:00, 10:00–11:30 y 11:30–1:00. Si el alumno de las 7:00
 * aparta 3 clases (hasta las 9:15), el rato libre siguiente arranca a las
 * 9:15 y los bloques se corren: 9:15, 10:45… Nada se pierde en el medio.
 *
 * El margen entre alumnos va entre bloque y bloque: con 30 min, 7:00–8:30 y
 * el siguiente a las 9:00.
 */
object BloquesAgenda {

    private const val MINUTO = 60_000L

    /**
     * Arranques de bloque dentro de [desde, hasta) (epoch millis), sin pisar
     * [ocupadas] (ya engordadas con el margen). Cada uno trae la tolerancia de
     * hueco para el cálculo de huecos muertos: el sobrante al final de su
     * rato libre (1 + sus minutos), que los bloques no pueden llenar y que
     * por eso no cuenta como un hueco que deja el alumno.
     */
    fun arranques(
        desde: Long,
        hasta: Long,
        ocupadas: List<LongRange>,
        bloqueMinutos: Int,
        margenMinutos: Int
    ): Map<Long, Int> {
        if (bloqueMinutos <= 0 || hasta <= desde) return emptyMap()
        val bloque = bloqueMinutos * MINUTO
        val margen = margenMinutos.coerceAtLeast(0) * MINUTO
        val paso = bloque + margen
        val resultado = linkedMapOf<Long, Int>()
        var cursor = desde

        fun partir(finRato: Long) {
            val largo = finRato - cursor
            if (largo < bloque) return
            val cuantos = (largo + margen) / paso
            val sobra = largo - (cuantos * bloque + (cuantos - 1) * margen)
            val tolerancia = (sobra / MINUTO).toInt() + 1
            for (i in 0 until cuantos) resultado[cursor + i * paso] = tolerancia
        }

        for (rango in ocupadas.filter { it.first < hasta && it.last > desde }.sortedBy { it.first }) {
            if (rango.first > cursor) partir(rango.first)
            cursor = maxOf(cursor, rango.last)
        }
        partir(hasta)
        return resultado
    }

    /**
     * Los bloques de una franja vacía, para mostrarle al instructor cómo
     * queda su día: 7:00–8:30, 8:30–10:00…
     */
    fun deLaFranja(franja: FranjaHoraria, bloqueMinutos: Int, margenMinutos: Int): List<FranjaHoraria> =
        arranques(
            desde = franja.inicio.toSecondOfDay() * 1000L,
            hasta = franja.fin.toSecondOfDay() * 1000L,
            ocupadas = emptyList(),
            bloqueMinutos = bloqueMinutos,
            margenMinutos = margenMinutos
        ).keys.map { millis ->
            val inicio = LocalTime.ofSecondOfDay(millis / 1000)
            FranjaHoraria(inicio, inicio.plusMinutes(bloqueMinutos.toLong()))
        }
}
