package com.carlostamayo.clasealvolante.domain.agenda

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Una jornada de trabajo del instructor: "de 7:00 a 1:00 p.m.". Dentro de cada
 * franja se reparten las clases (de la duración que configure el instructor)
 * que el alumno puede apartar.
 */
data class FranjaHoraria(
    val inicio: LocalTime,
    val fin: LocalTime
) {
    /** Minutos que dura la franja. Negativo o cero = franja inválida. */
    val duracionMinutos: Int
        get() = (fin.toSecondOfDay() - inicio.toSecondOfDay()) / 60

    val esValida: Boolean get() = duracionMinutos >= HorarioSemanal.MIN_MINUTOS_POR_CLASE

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

    /**
     * True si una clase que arranca a [inicio] y dura [minutos] cabe completa
     * dentro de alguna franja de ese día. Con franja de 6:00 a 13:00, una
     * clase de 12:00 a 13:30 NO cabe: se sale del horario.
     */
    fun cabeEnHorario(dia: DayOfWeek, inicio: LocalTime, minutos: Int): Boolean {
        val fin = inicio.plusMinutes(minutos.toLong())
        // fin <= inicio significa que dio la vuelta a medianoche.
        if (minutos > 0 && fin <= inicio) return false
        return franjasDe(dia).any { inicio >= it.inicio && fin <= it.fin }
    }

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
        /**
         * Lo que dura una clase si el instructor no ha configurado otra cosa.
         * Es la unidad con la que el alumno aparta. La duración vigente vive
         * en `PreferenciasHorario`; cada sesión guarda la suya al agendarse.
         */
        const val MINUTOS_POR_CLASE_PREDETERMINADO = 45

        /** La clase más corta que se puede configurar. */
        const val MIN_MINUTOS_POR_CLASE = 30

        /** La clase más larga que se puede configurar. */
        const val MAX_MINUTOS_POR_CLASE = 120

        /** Duraciones comunes que se ofrecen como atajo; cualquier otra se escribe. */
        val OPCIONES_MINUTOS_POR_CLASE: List<Int> = listOf(30, 45, 60, 90)

        /**
         * Cada cuántos minutos del reloj arranca una clase en la web: 30 =
         * 10:00, 10:30, 11:00…; un 11:15 solo si ahí queda libre la agenda
         * tras otra clase. 0 = lo más pegado posible (rejilla desde el inicio
         * de la franja, puede dar horas como 11:15).
         */
        const val PASO_INICIO_PREDETERMINADO = 30

        /** Opciones que se ofrecen en "Agenda y horarios", en ese orden. */
        val OPCIONES_PASO_INICIO: List<Int> = listOf(30, 60, 15, 0)

        fun pasoInicioValido(minutos: Int): Int =
            if (minutos in OPCIONES_PASO_INICIO) minutos else PASO_INICIO_PREDETERMINADO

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
     * Mínimo de clases por reserva si el instructor no ha configurado otro.
     * Hay quien no sale a la calle por una sola clase (2 seguidas = 1 h 30
     * con clases de 45 min) y quien sí: se cambia en Agenda y horarios y vive
     * en `PreferenciasHorario`.
     */
    const val MIN_CLASES_POR_RESERVA = 2

    /** Mínimos que se ofrecen en Agenda y horarios. */
    val OPCIONES_MIN_CLASES: List<Int> = listOf(1, 2, 3, 4)

    fun minClasesValido(minimo: Int): Int =
        if (minimo in OPCIONES_MIN_CLASES) minimo else MIN_CLASES_POR_RESERVA

    /**
     * Tope de clases que un alumno puede apartar desde su link en un mismo
     * día (sumando las que ya tiene ese día y las que pidió). 0 = sin tope:
     * así venía la app y así sigue si el instructor no lo cambia. Solo frena
     * la página de reservas; cuando agenda el instructor es un aviso.
     */
    const val SIN_TOPE_DIARIO = 0
    const val MAX_TOPE_DIARIO = 5

    /**
     * Topes diarios que se ofrecen: del mínimo por reserva a 5 (con mínimo 2
     * → 2, 3, 4, 5), más "sin tope". Un tope menor que el mínimo no tiene
     * sentido: el alumno no podría apartar ni una reserva.
     */
    fun opcionesTopeDiario(minimo: Int): List<Int> =
        listOf(SIN_TOPE_DIARIO) + (minClasesValido(minimo)..MAX_TOPE_DIARIO).toList()

    /** Deja el tope en una opción válida para ese mínimo (lo sube si quedó corto). */
    fun topeDiarioValido(tope: Int, minimo: Int): Int = when {
        tope == SIN_TOPE_DIARIO -> SIN_TOPE_DIARIO
        tope > MAX_TOPE_DIARIO || tope < 0 -> SIN_TOPE_DIARIO
        else -> maxOf(tope, minClasesValido(minimo))
    }

    /**
     * True si apartar [nuevas] clases un día en que el alumno ya tiene
     * [yaTiene] se pasa del [tope] diario. Sin tope, nunca.
     */
    fun superaTopeDiario(yaTiene: Int, nuevas: Int, tope: Int): Boolean =
        tope != SIN_TOPE_DIARIO && yaTiene + nuevas > tope

    /**
     * Tope técnico de clases seguidas en una reserva, solo para que nadie
     * mande un número absurdo desde la web. NO es un límite para el alumno:
     * lo que de verdad manda es que quepan en la franja y en su paquete (una
     * franja de 7 a. m. a 8 p. m. son 17 clases de 45 min).
     */
    const val MAX_CLASES_POR_RESERVA = 20

    /**
     * True si apartar [numeroClases] deja el paquete en un saldo que todavía
     * se puede agendar: nada, o al menos [minimo] clases. Con 5 restantes,
     * 2 deja 3 (bien), 3 deja 2 (bien), 5 deja 0 (bien), pero 4 deja 1 clase
     * suelta que ya no se puede programar sola.
     */
    fun dejaSaldoAgendable(
        numeroClases: Int,
        restantes: Int,
        minimo: Int = MIN_CLASES_POR_RESERVA
    ): Boolean {
        val quedan = restantes - numeroClases
        return quedan == 0 || quedan >= minimo
    }

    /**
     * Cuántas clases seguidas se pueden apartar de una vez, de [minimo] a
     * [tope], sin dejar clases sueltas en el paquete. [restantes] null = el
     * alumno no tiene paquete definido, así que no se filtra nada.
     */
    fun cantidadesPermitidas(
        tope: Int,
        restantes: Int?,
        minimo: Int = MIN_CLASES_POR_RESERVA
    ): List<Int> = (minimo..tope).filter {
        restantes == null || dejaSaldoAgendable(it, restantes, minimo)
    }

    /**
     * Clases del paquete de [tipo] que el alumno todavía no ha usado ni tiene
     * agendadas. Cuenta las previas a la app y todas las sesiones no
     * canceladas (tomadas y programadas) de ese tipo. Null si el alumno no
     * tiene paquete de ese tipo: entonces no hay saldo que cuidar.
     */
    fun restantesDelPaquete(
        alumno: AlumnoEntity,
        tipo: TipoVehiculo,
        sesiones: List<SesionEntity>
    ): Int? {
        val (asignadas, previas) = when (tipo) {
            TipoVehiculo.CARRO -> alumno.clasesAsignadasCarro to alumno.clasesPreviasCarro
            TipoVehiculo.MOTO -> alumno.clasesAsignadasMoto to alumno.clasesPreviasMoto
        }
        if (asignadas <= 0) return null
        val usadas = sesiones
            .filter { it.estado != EstadoSesion.CANCELADA && it.tipoClase == tipo }
            .sumOf { it.numeroClases }
        return (asignadas - previas - usadas).coerceAtLeast(0)
    }

    /** Con clases de 45 min: "1 h 30" para 2 clases, "3 h" para 4, "3 h 45" para 5. */
    fun duracionTexto(numeroClases: Int, minutosPorClase: Int): String {
        val minutos = numeroClases * minutosPorClase
        val horas = minutos / 60
        val resto = minutos % 60
        return when {
            horas == 0 -> "$resto min"
            resto == 0 -> "$horas h"
            else -> "$horas h $resto"
        }
    }
}
