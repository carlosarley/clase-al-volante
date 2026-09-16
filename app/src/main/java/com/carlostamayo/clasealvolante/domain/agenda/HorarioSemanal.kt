package com.carlostamayo.clasealvolante.domain.agenda

import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Una jornada de trabajo del instructor: "de 7:00 a 1:00 p.m.". Dentro de cada
 * franja se reparten las clases de 45 minutos que el alumno puede apartar.
 */
data class FranjaHoraria(
    val inicio: LocalTime,
    val fin: LocalTime
) {
    /** Minutos que dura la franja. Negativo o cero = franja inválida. */
    val duracionMinutos: Int
        get() = (fin.toSecondOfDay() - inicio.toSecondOfDay()) / 60

    val esValida: Boolean get() = duracionMinutos >= HorarioSemanal.MINUTOS_POR_CLASE

    /** "07:00-13:00" — formato estable con el que se persiste. */
    fun aTexto(): String = "${hhmm(inicio)}-${hhmm(fin)}"

    companion object {
        fun de(horaInicio: Int, minutoInicio: Int, horaFin: Int, minutoFin: Int) =
            FranjaHoraria(
                LocalTime.of(horaInicio, minutoInicio),
                LocalTime.of(horaFin, minutoFin)
            )

        /** Parsea "07:00-13:00". Devuelve null si el texto está corrupto. */
        fun deTexto(texto: String): FranjaHoraria? {
            val partes = texto.trim().split("-")
            if (partes.size != 2) return null
            val inicio = runCatching { LocalTime.parse(partes[0].trim()) }.getOrNull()
                ?: return null
            val fin = runCatching { LocalTime.parse(partes[1].trim()) }.getOrNull()
                ?: return null
            val franja = FranjaHoraria(inicio, fin)
            return if (franja.esValida) franja else null
        }

        fun hhmm(hora: LocalTime): String =
            "%02d:%02d".format(hora.hour, hora.minute)
    }
}

/**
 * Los horarios en los que el instructor está disponible, día por día. Cada día
 * puede tener varias franjas (típico: una en la mañana y otra en la tarde, con
 * el almuerzo por fuera). Un día sin franjas es día libre.
 *
 * El instructor los edita desde "Mi cuenta"; [PREDETERMINADO] es solo el punto
 * de partida de una instalación nueva.
 */
data class HorarioSemanal(
    val franjasPorDia: Map<DayOfWeek, List<FranjaHoraria>>
) {
    fun franjasDe(dia: DayOfWeek): List<FranjaHoraria> =
        franjasPorDia[dia].orEmpty().filter { it.esValida }.sortedBy { it.inicio }

    /** True si no hay ni una franja en toda la semana (nada que ofrecer). */
    fun estaVacio(): Boolean = DayOfWeek.entries.all { franjasDe(it).isEmpty() }

    /**
     * Serializa a "TUESDAY=07:00-13:00,14:30-17:30;WEDNESDAY=…". Los días sin
     * franjas no se escriben. Se guarda así en SharedPreferences para no
     * arrastrar una librería de JSON por un dato tan pequeño.
     */
    fun aTexto(): String = DayOfWeek.entries
        .mapNotNull { dia ->
            val franjas = franjasDe(dia)
            if (franjas.isEmpty()) null
            else "${dia.name}=" + franjas.joinToString(",") { it.aTexto() }
        }
        .joinToString(";")

    companion object {
        /** Lo que dura una clase. Es la unidad con la que el alumno aparta. */
        const val MINUTOS_POR_CLASE = 45

        /**
         * Reconstruye el horario desde el texto de [aTexto]. Los días o franjas
         * corruptos se ignoran en vez de tumbar la lectura: vale más un horario
         * incompleto que ninguno.
         */
        fun deTexto(texto: String): HorarioSemanal {
            val mapa = mutableMapOf<DayOfWeek, List<FranjaHoraria>>()
            for (bloqueDia in texto.split(";")) {
                val partes = bloqueDia.split("=")
                if (partes.size != 2) continue
                val dia = runCatching { DayOfWeek.valueOf(partes[0].trim()) }.getOrNull()
                    ?: continue
                val franjas = partes[1].split(",").mapNotNull { FranjaHoraria.deTexto(it) }
                if (franjas.isNotEmpty()) mapa[dia] = franjas
            }
            return HorarioSemanal(mapa)
        }

        /**
         * Jornada de arranque: mañana de 7:00 a 1:00 y tarde de 2:30 a 5:30,
         * de martes a domingo. El lunes queda libre. Es solo un punto de
         * partida — el instructor lo ajusta desde "Mi cuenta".
         */
        private val JORNADA_TIPO = listOf(
            FranjaHoraria.de(7, 0, 13, 0),
            FranjaHoraria.de(14, 30, 17, 30)
        )

        val PREDETERMINADO = HorarioSemanal(
            mapOf(
                DayOfWeek.TUESDAY to JORNADA_TIPO,
                DayOfWeek.WEDNESDAY to JORNADA_TIPO,
                DayOfWeek.THURSDAY to JORNADA_TIPO,
                DayOfWeek.FRIDAY to JORNADA_TIPO,
                DayOfWeek.SATURDAY to JORNADA_TIPO,
                DayOfWeek.SUNDAY to JORNADA_TIPO
            )
        )

        /** Nombres en español para la UI, en orden de lunes a domingo. */
        val NOMBRES_DIA: Map<DayOfWeek, String> = mapOf(
            DayOfWeek.MONDAY to "Lunes",
            DayOfWeek.TUESDAY to "Martes",
            DayOfWeek.WEDNESDAY to "Miércoles",
            DayOfWeek.THURSDAY to "Jueves",
            DayOfWeek.FRIDAY to "Viernes",
            DayOfWeek.SATURDAY to "Sábado",
            DayOfWeek.SUNDAY to "Domingo"
        )
    }
}

/**
 * Topes que aplican a cada alumno. Los pide el instructor para que nadie le
 * cope la agenda: un alumno no avanza más rápido tomando 8 clases seguidas, y
 * dejar días libres permite repartir el cupo entre varios.
 */
/**
 * Cuándo se ofrece un tipo de clase (carro o moto) en la página de reservas.
 *
 * El caso típico del instructor: sale en carro casi siempre, y solo saca la
 * moto los días en que el carro tiene Pico y Placa. Eso es
 * [SIEMPRE] para el carro y [SOLO_DE_RESPALDO] para la moto.
 */
enum class ModoOferta {
    /** Se ofrece cualquier día que haya vehículo de ese tipo sin restricción. */
    SIEMPRE,

    /**
     * Solo se ofrece los días en que NINGÚN tipo marcado como [SIEMPRE] está
     * disponible. Sirve para que la moto aparezca únicamente cuando el carro
     * no puede salir.
     */
    SOLO_DE_RESPALDO,

    /** No se ofrece nunca desde la web (el instructor lo agenda a mano). */
    NUNCA;

    companion object {
        fun deTexto(texto: String?): ModoOferta =
            entries.firstOrNull { it.name == texto } ?: SIEMPRE
    }
}

object LimitesReserva {
    /**
     * Mínimo de clases por reserva. No se sale a la calle por 45 minutos: la
     * clase más corta que se agenda son 2 clases seguidas (1 h 30).
     */
    const val MIN_CLASES_POR_RESERVA = 2

    /** Máximo de clases de 45 min que un alumno puede tomar en un mismo día. */
    const val MAX_CLASES_POR_DIA = 5

    /** Máximo de días distintos en los que un alumno puede tener clases apartadas. */
    const val MAX_DIAS_CON_RESERVA = 2

    /** "1 h 30" para el mínimo, "3 h 45" para 5 clases. */
    fun duracionTexto(numeroClases: Int): String {
        val minutos = numeroClases * HorarioSemanal.MINUTOS_POR_CLASE
        val horas = minutos / 60
        val resto = minutos % 60
        return when {
            horas == 0 -> "$resto min"
            resto == 0 -> "$horas h"
            else -> "$horas h $resto"
        }
    }
}
