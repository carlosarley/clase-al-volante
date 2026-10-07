package com.carlostamayo.clasealvolante.domain.agenda

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Una hora de arranque que el alumno puede apartar, con cuántas clases seguidas
 * caben a partir de ahí.
 *
 * [vehiculoId] y [placa] son para uso interno del instructor (al aprobar la
 * reserva se asigna ese vehículo). NO se publican en la web: el alumno solo
 * necesita saber fecha, hora, cuántas clases caben y si es carro o moto.
 */
data class SlotDisponible(
    val fecha: LocalDate,
    val inicio: LocalTime,
    val maxClases: Int,
    val tipo: TipoVehiculo,
    val vehiculoId: Long,
    val placa: String,
    /** Duración de cada clase con la que se calculó el slot. */
    val minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO
) {
    /** Hora a la que terminaría si aparta todas las clases que caben. */
    val finMaximo: LocalTime get() = inicio.plusMinutes((maxClases * minutosPorClase).toLong())
}

/**
 * Calcula qué horas quedan libres para que un alumno aparte desde la web.
 *
 * Es una función pura (no toca Room, red ni relojes globales): recibe todo lo
 * que necesita y devuelve la lista. Así se puede probar el cruce de Pico y
 * Placa y de agenda ocupada sin levantar la app.
 *
 * Reglas que aplica:
 *  0. Nada en un día congelado por el instructor (ver
 *     `PreferenciasDiasBloqueados`): ese día no se ofrece, punto. Y nada que
 *     pise una hora congelada de ese día (la hora 13 tapa de 1:00 a 2:00).
 *  1. Solo dentro de las franjas que el instructor declaró para ese día.
 *  2. Las clases arrancan cada `minutosPorClase` minutos
 *     desde el inicio de la franja, y la última tiene que caber completa. Un
 *     hueco donde no quepan al menos [LimitesReserva.MIN_CLASES_POR_RESERVA]
 *     clases seguidas no se ofrece.
 *  3. Nada que empiece antes de `ahora + anticipacionMinimaHoras`.
 *  4. Nada que choque con una clase ya agendada. Cada clase existente se
 *     "engorda" [margenMinutos] por lado, que es el tiempo que el instructor
 *     necesita para desplazarse entre un alumno y el siguiente.
 *  5. El instructor no se clona: una clase a la vez, aunque tenga varios
 *     vehículos. El vehículo solo decide CUÁL usar, no cuántas en paralelo.
 *  6. Debe quedar al menos un vehículo del tipo pedido sin Pico y Placa.
 */
object CalculadorDisponibilidad {

    fun calcular(
        desde: LocalDate,
        diasHaciaAdelante: Int,
        horario: HorarioSemanal,
        vehiculos: List<VehiculoEntity>,
        sesiones: List<SesionEntity>,
        ciudad: String,
        zona: ZoneId,
        ahoraMillis: Long,
        anticipacionMinimaHoras: Long,
        margenMinutos: Int,
        modoPorTipo: Map<TipoVehiculo, ModoOferta> = emptyMap(),
        /** Días que el instructor congeló: no se ofrece ni un bloque en ellos. */
        diasBloqueados: Set<LocalDate> = emptySet(),
        /** Horas congeladas por fecha (0–23): ninguna clase puede pisarlas. */
        horasBloqueadas: Map<LocalDate, Set<Int>> = emptyMap(),
        minClasesPorReserva: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
        maxClasesPorReserva: Int = LimitesReserva.MAX_CLASES_POR_RESERVA,
        /** Duración de cada clase nueva (la que configuró el instructor). */
        minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO,
        /**
         * Cada cuántos minutos del reloj puede arrancar una clase (30 = solo
         * a las :00 y :30). 0 = sin redondear: se ofrece lo más pegado posible.
         */
        pasoInicioMinutos: Int = 0
    ): List<SlotDisponible> {
        if (vehiculos.isEmpty() || horario.estaVacio() || minutosPorClase <= 0) {
            return emptyList()
        }

        // Las horas congeladas se tratan como clases ya agendadas, pero sin
        // margen: no hay que desplazarse a ningún lado.
        val ocupadas = intervalosOcupados(sesiones, margenMinutos) +
            intervalosCongelados(horasBloqueadas, zona)
        val noAntesDe = ahoraMillis + anticipacionMinimaHoras * 3_600_000L
        val resultado = mutableListOf<SlotDisponible>()

        for (offset in 0 until diasHaciaAdelante) {
            val fecha = desde.plusDays(offset.toLong())
            if (fecha in diasBloqueados) continue
            val franjas = horario.franjasDe(fecha.dayOfWeek)
            if (franjas.isEmpty()) continue

            // El Pico y Placa depende de la fecha, no de la hora: se resuelve
            // una sola vez por día para todos los slots.
            val vehiculoPorTipo = tiposOfrecidosEse(
                fecha = fecha,
                vehiculos = vehiculos,
                ciudad = ciudad,
                modoPorTipo = modoPorTipo
            )
            if (vehiculoPorTipo.isEmpty()) continue

            for (franja in franjas) {
                val arranques = if (pasoInicioMinutos > 0) {
                    arranquesEnPunto(franja, minutosPorClase, pasoInicioMinutos)
                } else {
                    arranquesPosibles(fecha, franja, ocupadas, zona, minutosPorClase)
                }
                for (inicio in arranques) {
                    val inicioMillis = millisDe(fecha, inicio, zona)
                    if (inicioMillis < noAntesDe) continue

                    val maxClases = clasesQueCaben(
                        fecha = fecha,
                        inicio = inicio,
                        franja = franja,
                        zona = zona,
                        ocupadas = ocupadas,
                        tope = maxClasesPorReserva,
                        duracionClase = minutosPorClase
                    )
                    // Un hueco donde no cabe la reserva mínima no se ofrece.
                    if (maxClases >= minClasesPorReserva) {
                        for ((tipo, vehiculo) in vehiculoPorTipo) {
                            resultado += SlotDisponible(
                                fecha = fecha,
                                inicio = inicio,
                                maxClases = maxClases,
                                tipo = tipo,
                                vehiculoId = vehiculo.id,
                                placa = vehiculo.placa,
                                minutosPorClase = minutosPorClase
                            )
                        }
                    }
                }
            }
        }
        return resultado
    }

    /**
     * A qué horas puede arrancar una clase dentro de la franja.
     *
     * Son dos series combinadas:
     *  1. La rejilla desde el inicio de la franja, cada clase (45 minutos por
     *     defecto).
     *  2. El momento en que queda libre después de cada clase ya agendada
     *     (su fin más el margen).
     *
     * La segunda es la que evita huecos muertos. Sin ella, una clase que
     * termina a las 10:30 en una franja que arrancó a las 7:00 dejaría el
     * siguiente arranque en 10:45 —porque la rejilla va 7:00, 7:45, 8:30…— y
     * se perderían 15 minutos en cada corte.
     */
    private fun arranquesPosibles(
        fecha: LocalDate,
        franja: FranjaHoraria,
        ocupadas: List<LongRange>,
        zona: ZoneId,
        duracionClase: Int
    ): List<LocalTime> {
        val candidatos = sortedSetOf<LocalTime>()

        var hora = franja.inicio
        while (cabeUnaClase(hora, franja, duracionClase)) {
            candidatos += hora
            hora = hora.plusMinutes(duracionClase.toLong())
        }

        for (rango in ocupadas) {
            val quedaLibre = Instant.ofEpochMilli(rango.last).atZone(zona)
            // Solo interesan las clases de ESTE día: una que termina pasada la
            // medianoche no abre un arranque en la franja de hoy.
            if (quedaLibre.toLocalDate() != fecha) continue
            val libreA = quedaLibre.toLocalTime()
            if (libreA >= franja.inicio && cabeUnaClase(libreA, franja, duracionClase)) {
                candidatos += libreA
            }
        }
        return candidatos.toList()
    }

    /**
     * Arranques alineados al reloj: con [paso] 30 solo 7:00, 7:30, 8:00…
     * aunque la franja arranque a las 7:15 o la clase anterior termine a las
     * 11:15. Hay instructores que prefieren horas redondas aunque se pierda
     * un rato entre clase y clase.
     */
    private fun arranquesEnPunto(
        franja: FranjaHoraria,
        duracionClase: Int,
        paso: Int
    ): List<LocalTime> {
        val inicioMin = franja.inicio.toSecondOfDay() / 60
        // Primera marca del reloj que no cae antes del inicio de la franja.
        var minuto = (inicioMin + paso - 1) / paso * paso
        val resultado = mutableListOf<LocalTime>()
        while (minuto < 24 * 60) {
            val hora = LocalTime.of(minuto / 60, minuto % 60)
            if (!cabeUnaClase(hora, franja, duracionClase)) break
            resultado += hora
            minuto += paso
        }
        return resultado
    }

    /**
     * Cuántas clases consecutivas caben desde [inicio] sin salirse de la franja
     * ni pisar una clase existente. Devuelve 0 si no cabe ni una.
     */
    private fun clasesQueCaben(
        fecha: LocalDate,
        inicio: LocalTime,
        franja: FranjaHoraria,
        zona: ZoneId,
        ocupadas: List<LongRange>,
        tope: Int,
        duracionClase: Int
    ): Int {
        val inicioMillis = millisDe(fecha, inicio, zona)
        var cabe = 0
        for (n in 1..tope) {
            val finHora = inicio.plusMinutes((duracionClase * n).toLong())
            // No se puede pasar del fin de la franja...
            if (finHora > franja.fin) break
            // ...ni cruzar la medianoche (plusMinutes da la vuelta al reloj).
            if (finHora <= inicio) break

            val finMillis = inicioMillis + duracionClase * n * 60_000L
            // El margen ya viene incluido a lado y lado en los intervalos
            // "engordados" de las clases existentes, así que aquí se compara
            // la clase nueva en crudo.
            val choca = ocupadas.any { inicioMillis < it.last && finMillis > it.first }
            if (choca) break
            cabe = n
        }
        return cabe
    }

    private fun cabeUnaClase(
        inicio: LocalTime,
        franja: FranjaHoraria,
        duracionClase: Int
    ): Boolean {
        val fin = inicio.plusMinutes(duracionClase.toLong())
        // fin <= inicio significa que dio la vuelta a medianoche.
        return fin > inicio && fin <= franja.fin
    }

    /**
     * Rangos [inicio, fin) que ya están tomados, cada uno ampliado
     * [margenMinutos] por lado. Las clases canceladas liberan su franja.
     */
    private fun intervalosOcupados(
        sesiones: List<SesionEntity>,
        margenMinutos: Int
    ): List<LongRange> {
        val margen = margenMinutos * 60_000L
        return sesiones
            .filter { it.estado != EstadoSesion.CANCELADA }
            .map {
                // Cada clase ocupa lo que duraba cuando se agendó, aunque el
                // instructor haya cambiado la duración después.
                val fin = it.fechaInicio + it.duracionMinutos * 60_000L
                (it.fechaInicio - margen)..(fin + margen)
            }
    }

    /** Cada hora congelada como rango [h:00, h+1:00) en epoch millis. */
    private fun intervalosCongelados(
        horas: Map<LocalDate, Set<Int>>,
        zona: ZoneId
    ): List<LongRange> = horas.flatMap { (fecha, delDia) ->
        delDia.map { h ->
            val desde = millisDe(fecha, LocalTime.of(h, 0), zona)
            desde..(desde + 3_600_000L)
        }
    }

    /**
     * Qué tipos de clase se ofrecen una fecha concreta, con el vehículo que se
     * usaría para cada uno. Cruza tres cosas:
     *
     *  1. Que el instructor tenga un vehículo de ese tipo.
     *  2. Que ese vehículo pueda circular (Pico y Placa).
     *  3. El modo que el instructor configuró para el tipo.
     *
     * Los [ModoOferta.SOLO_DE_RESPALDO] entran únicamente si ese día no quedó
     * disponible ningún tipo marcado como [ModoOferta.SIEMPRE]: así la moto
     * aparece solo los días en que el carro no puede salir.
     */
    fun tiposOfrecidosEse(
        fecha: LocalDate,
        vehiculos: List<VehiculoEntity>,
        ciudad: String,
        modoPorTipo: Map<TipoVehiculo, ModoOferta>
    ): Map<TipoVehiculo, VehiculoEntity> {
        val disponibles = TipoVehiculo.entries.mapNotNull { tipo ->
            if (modoPorTipo.modoDe(tipo) == ModoOferta.NUNCA) return@mapNotNull null
            vehiculoLibreDePicoYPlaca(vehiculos, tipo, fecha, ciudad)
                ?.let { tipo to it }
        }.toMap()

        val principales = disponibles.filterKeys {
            modoPorTipo.modoDe(it) == ModoOferta.SIEMPRE
        }
        // Si hoy salió al menos un tipo principal, los de respaldo se quedan
        // guardados. Si no, los de respaldo toman el relevo.
        return principales.ifEmpty { disponibles }
    }

    private fun Map<TipoVehiculo, ModoOferta>.modoDe(tipo: TipoVehiculo): ModoOferta =
        this[tipo] ?: ModoOferta.SIEMPRE

    /**
     * Primer vehículo del tipo pedido que puede circular esa fecha. Devuelve
     * null si el instructor no tiene vehículos de ese tipo, o si TODOS los que
     * tiene están en Pico y Placa ese día.
     */
    fun vehiculoLibreDePicoYPlaca(
        vehiculos: List<VehiculoEntity>,
        tipo: TipoVehiculo,
        fecha: LocalDate,
        ciudad: String
    ): VehiculoEntity? = vehiculos
        .filter { it.tipo == tipo }
        .firstOrNull {
            PicoYPlacaValidator.validar(
                it.placa, fecha, ciudad, it.tipo
            ) is ResultadoPicoYPlaca.SinRestriccion
        }

    /** Instante epoch del inicio de un slot en la zona horaria dada. */
    fun millisDe(fecha: LocalDate, hora: LocalTime, zona: ZoneId): Long =
        fecha.atTime(hora).atZone(zona).toInstant().toEpochMilli()
}
