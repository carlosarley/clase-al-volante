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
    val minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO,
    /**
     * Cuántas clases se pueden pedir desde esta hora sin dejar un hueco
     * muerto antes de la clase siguiente. No siempre son todas hasta
     * [maxClases]: con mínimo 2 clases de 45 min y otra clase a las 11:30,
     * desde las 8:00 sirven 2 (quedan 2 h libres), pero no 3 (quedaría 1 h
     * 15 muerta) ni 4 (quedarían 30 min muertos).
     */
    val cantidades: List<Int> = (1..maxClases).toList(),
    /**
     * Cuántas clases caben de verdad desde esta hora, aunque dejen un hueco
     * muerto. Para cuando el alumno MUEVE una clase: ahí solo frena un choque.
     */
    val cabenClases: Int = maxClases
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
 *     pise un rango congelado de ese día (de 9:00 a 10:30, por ejemplo).
 *  1. Solo dentro de las franjas que el instructor declaró para ese día.
 *  2. Las clases arrancan cada `minutosPorClase` minutos
 *     desde el inicio de la franja, y la última tiene que caber completa. Un
 *     hueco donde no quepa la reserva mínima del instructor no se ofrece.
 *  3. Nada que empiece antes de `ahora + anticipacionMinimaHoras`.
 *  4. Nada que choque con una clase ya agendada. Cada clase existente se
 *     "engorda" [margenMinutos] por lado, que es el tiempo que el instructor
 *     necesita para desplazarse entre un alumno y el siguiente.
 *  5. El instructor no se clona: una clase a la vez, aunque tenga varios
 *     vehículos. El vehículo solo decide CUÁL usar, no cuántas en paralelo.
 *  6. Debe quedar al menos un vehículo del tipo pedido sin Pico y Placa.
 *  7. Sin huecos muertos: la reserva no puede dejar, pegado a una clase o a
 *     un rango congelado, un rato donde no quepa la reserva mínima (con
 *     mínimo 2 clases de 45 min, cualquier rato de menos de 1 h 30: 30 min,
 *     45 min, 1 h). Se toleran los ratos más cortos que el paso de las horas
 *     de inicio, porque esos los impone el redondeo. Solo aplica a la web:
 *     el instructor, agendando a mano, puede dejar el hueco que quiera.
 *  8. Por bloques (si el instructor lo activó): cada rato libre se parte en
 *     bloques de la reserva mínima (2 × 45 = 1 h 30) desde su comienzo. Con
 *     franja de 7:00 a 1:00 quedan 7:00, 8:30, 10:00 y 11:30. Si un alumno
 *     aparta más clases, el rato libre siguiente arranca donde él termina y
 *     los bloques se corren solos.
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
        /** Rangos congelados por fecha: ninguna clase puede pisarlos. */
        rangosCongelados: Map<LocalDate, List<FranjaHoraria>> = emptyMap(),
        minClasesPorReserva: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
        maxClasesPorReserva: Int = LimitesReserva.MAX_CLASES_POR_RESERVA,
        /** Duración de cada clase nueva (la que configuró el instructor). */
        minutosPorClase: Int = HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO,
        /**
         * Cada cuántos minutos del reloj puede arrancar una clase (30 = solo
         * a las :00 y :30). 0 = sin redondear: se ofrece lo más pegado posible.
         */
        pasoInicioMinutos: Int = 0,
        /** Ofrecer bloques de la reserva mínima en vez de horas de reloj. */
        porBloques: Boolean = false
    ): List<SlotDisponible> {
        if (vehiculos.isEmpty() || horario.estaVacio() || minutosPorClase <= 0) {
            return emptyList()
        }

        // Los rangos congelados se tratan como clases ya agendadas, pero sin
        // margen: no hay que desplazarse a ningún lado.
        val ocupadas = intervalosOcupados(sesiones, margenMinutos) +
            intervalosCongelados(rangosCongelados, zona)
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
                val arranques = arranquesDeLaFranja(
                    fecha, franja, ocupadas, zona, minutosPorClase, pasoInicioMinutos,
                    bloqueMinutos = if (porBloques) minClasesPorReserva * minutosPorClase else 0,
                    margenMinutos = margenMinutos
                )
                for ((inicio, tolerancia) in arranques) {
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
                    val cantidades = cantidadesSinHuecoMuerto(
                        fecha = fecha,
                        inicio = inicio,
                        franja = franja,
                        zona = zona,
                        ocupadas = ocupadas,
                        minimo = minClasesPorReserva,
                        maxClases = maxClases,
                        duracionClase = minutosPorClase,
                        tolerancia = tolerancia,
                        revisarAntes = true
                    )
                    // Un hueco donde no cabe la reserva mínima (o donde toda
                    // reserva dejaría un rato perdido) no se ofrece.
                    if (cantidades.isNotEmpty()) {
                        for ((tipo, vehiculo) in vehiculoPorTipo) {
                            resultado += SlotDisponible(
                                fecha = fecha,
                                inicio = inicio,
                                maxClases = cantidades.last(),
                                tipo = tipo,
                                vehiculoId = vehiculo.id,
                                placa = vehiculo.placa,
                                minutosPorClase = minutosPorClase,
                                cantidades = cantidades,
                                cabenClases = maxClases
                            )
                        }
                    }
                }
            }
        }
        return resultado
    }

    /**
     * Cuántas clases puede tener una clase YA agendada si el alumno pide
     * cambiar la cantidad sin moverla de hora: las que caben desde su inicio
     * sin pisar otra clase ni un rango congelado y sin salirse de la franja.
     * Aquí no se cuidan los huecos muertos: si nada choca, es mejor que el
     * alumno cambie a que cancele la clase. Lista vacía si ese día
     * está congelado o si la clase quedó fuera del horario (la agendó el
     * instructor a mano): ahí solo él decide.
     *
     * Usa la duración con la que se agendó la clase, no la configurada hoy.
     */
    fun cantidadesEnSuLugar(
        sesion: SesionEntity,
        horario: HorarioSemanal,
        sesiones: List<SesionEntity>,
        zona: ZoneId,
        margenMinutos: Int,
        diasBloqueados: Set<LocalDate> = emptySet(),
        rangosCongelados: Map<LocalDate, List<FranjaHoraria>> = emptyMap(),
        minClasesPorReserva: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
        maxClasesPorReserva: Int = LimitesReserva.MAX_CLASES_POR_RESERVA,
        pasoInicioMinutos: Int = 0
    ): List<Int> {
        val duracion = sesion.minutosPorClase
        if (duracion <= 0) return emptyList()
        val momento = Instant.ofEpochMilli(sesion.fechaInicio).atZone(zona)
        val fecha = momento.toLocalDate()
        val inicio = momento.toLocalTime()
        if (fecha in diasBloqueados) return emptyList()
        val franja = horario.franjasDe(fecha.dayOfWeek)
            .firstOrNull { inicio >= it.inicio && inicio < it.fin }
            ?: return emptyList()

        val ocupadas = intervalosOcupados(
            sesiones.filter { it.id != sesion.id }, margenMinutos
        ) + intervalosCongelados(rangosCongelados, zona)
        val maxClases = clasesQueCaben(
            fecha, inicio, franja, zona, ocupadas, maxClasesPorReserva, duracion
        )
        return (minClasesPorReserva..maxClases).toList()
    }

    /**
     * Horas del MISMO día a las que el alumno puede mover una clase ya
     * agendada, con cuántas clases caben en cada una. A diferencia de los
     * slots publicados, aquí su propia clase no cuenta como ocupada: con 4
     * clases a las 2:30 (hasta las 5:30) puede pedir 2 a las 3:30. Su misma
     * hora sale de [cantidadesEnSuLugar]. Como ahí, solo bloquea un choque de
     * verdad, no un hueco muerto. Nada antes de [noAntesDeMillis].
     */
    fun horasEnSuDia(
        sesion: SesionEntity,
        horario: HorarioSemanal,
        sesiones: List<SesionEntity>,
        zona: ZoneId,
        margenMinutos: Int,
        noAntesDeMillis: Long,
        diasBloqueados: Set<LocalDate> = emptySet(),
        rangosCongelados: Map<LocalDate, List<FranjaHoraria>> = emptyMap(),
        minClasesPorReserva: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
        maxClasesPorReserva: Int = LimitesReserva.MAX_CLASES_POR_RESERVA,
        pasoInicioMinutos: Int = 0,
        porBloques: Boolean = false
    ): Map<LocalTime, List<Int>> {
        val duracion = sesion.minutosPorClase
        if (duracion <= 0) return emptyMap()
        val momento = Instant.ofEpochMilli(sesion.fechaInicio).atZone(zona)
        val fecha = momento.toLocalDate()
        if (fecha in diasBloqueados) return emptyMap()

        val ocupadas = intervalosOcupados(
            sesiones.filter { it.id != sesion.id }, margenMinutos
        ) + intervalosCongelados(rangosCongelados, zona)
        val resultado = sortedMapOf<LocalTime, List<Int>>()
        for (franja in horario.franjasDe(fecha.dayOfWeek)) {
            val arranques = arranquesDeLaFranja(
                fecha, franja, ocupadas, zona, duracion, pasoInicioMinutos,
                bloqueMinutos = if (porBloques) minClasesPorReserva * duracion else 0,
                margenMinutos = margenMinutos
            ).keys
            for (inicio in arranques) {
                if (millisDe(fecha, inicio, zona) < noAntesDeMillis) continue
                val maxClases = clasesQueCaben(
                    fecha, inicio, franja, zona, ocupadas, maxClasesPorReserva, duracion
                )
                if (maxClases >= minClasesPorReserva) {
                    resultado[inicio] = (minClasesPorReserva..maxClases).toList()
                }
            }
        }
        resultado.remove(momento.toLocalTime())
        val enSuLugar = cantidadesEnSuLugar(
            sesion, horario, sesiones, zona, margenMinutos, diasBloqueados,
            rangosCongelados, minClasesPorReserva, maxClasesPorReserva, pasoInicioMinutos
        )
        if (enSuLugar.isNotEmpty()) resultado[momento.toLocalTime()] = enSuLugar
        return resultado
    }

    /**
     * De [minimo] a [maxClases], las cantidades que no dejan un hueco muerto
     * pegado a una clase o rango congelado de la misma franja. Un hueco es
     * muerto si no cabe en él la reserva mínima ([minimo] clases), salvo que
     * sea más corto que [tolerancia] (el paso de las horas de inicio): ese lo
     * pone el redondeo y no hay cómo evitarlo. Contra el borde de la franja
     * no se mide: ahí no hay otra clase que quede mal pegada.
     *
     * Con [revisarAntes] también se mira el rato entre la ocupación anterior
     * y [inicio]; si es muerto, no sirve ninguna cantidad.
     */
    private fun cantidadesSinHuecoMuerto(
        fecha: LocalDate,
        inicio: LocalTime,
        franja: FranjaHoraria,
        zona: ZoneId,
        ocupadas: List<LongRange>,
        minimo: Int,
        maxClases: Int,
        duracionClase: Int,
        tolerancia: Int,
        revisarAntes: Boolean
    ): List<Int> {
        if (maxClases < minimo) return emptyList()
        val inicioMillis = millisDe(fecha, inicio, zona)
        val franjaDesde = millisDe(fecha, franja.inicio, zona)
        val franjaHasta = millisDe(fecha, franja.fin, zona)
        val reservaMinima = minimo * duracionClase

        fun esMuerto(huecoMillis: Long): Boolean {
            val minutos = huecoMillis / 60_000L
            return minutos > 0 && minutos < reservaMinima && minutos >= tolerancia
        }

        if (revisarAntes) {
            val anterior = ocupadas.filter { it.last <= inicioMillis }.maxOfOrNull { it.last }
            if (anterior != null && anterior >= franjaDesde && esMuerto(inicioMillis - anterior)) {
                return emptyList()
            }
        }
        // Lo que viene después: como las [maxClases] caben sin choque, la
        // ocupación siguiente arranca después del fin de cualquiera de ellas.
        val siguiente = ocupadas.filter { it.first >= inicioMillis }
            .minOfOrNull { it.first }
            ?.takeIf { it <= franjaHasta }
        return (minimo..maxClases).filter { n ->
            siguiente == null ||
                !esMuerto(siguiente - (inicioMillis + duracionClase * n * 60_000L))
        }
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
     *  3. Las que terminan justo cuando arranca la siguiente ocupación.
     *
     * La segunda y la tercera son las que evitan huecos muertos. Sin ellas, una clase que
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

        candidatos += arranquesAlQuedarLibre(fecha, franja, ocupadas, zona, duracionClase)

        // Y los que terminan justo cuando arranca lo siguiente (una clase o
        // un rango congelado): con clase a las 9:00, 7:30 llega pegado con 2
        // clases de 45, mientras que la rejilla de 7:00 dejaría 30 min muertos.
        for (rango in ocupadas) {
            val ocupaDesde = Instant.ofEpochMilli(rango.first).atZone(zona)
            if (ocupaDesde.toLocalDate() != fecha) continue
            val hasta = ocupaDesde.toLocalTime()
            if (hasta <= franja.inicio || hasta > franja.fin) continue
            var arranque = hasta.minusMinutes(duracionClase.toLong())
            while (arranque >= franja.inicio && arranque < hasta) {
                candidatos += arranque
                arranque = arranque.minusMinutes(duracionClase.toLong())
            }
        }
        return candidatos.toList()
    }

    /**
     * Arranques alineados al reloj: con [paso] 30 solo 7:00, 7:30, 8:00…
     * aunque la franja arranque a las 7:15. Hay instructores que prefieren
     * horas redondas.
     *
     * La única excepción es arrancar pegado a una clase ya agendada (su fin
     * más el margen): si el alumno de las 8:00 toma 3 clases y termina a las
     * 10:15, se ofrece 10:15 para no perder ese rato. Nunca un :15 suelto.
     */
    private fun arranquesEnPunto(
        fecha: LocalDate,
        franja: FranjaHoraria,
        ocupadas: List<LongRange>,
        zona: ZoneId,
        duracionClase: Int,
        paso: Int
    ): List<LocalTime> {
        val inicioMin = franja.inicio.toSecondOfDay() / 60
        // Primera marca del reloj que no cae antes del inicio de la franja.
        var minuto = (inicioMin + paso - 1) / paso * paso
        val resultado = sortedSetOf<LocalTime>()
        while (minuto < 24 * 60) {
            val hora = LocalTime.of(minuto / 60, minuto % 60)
            if (!cabeUnaClase(hora, franja, duracionClase)) break
            resultado += hora
            minuto += paso
        }
        resultado += arranquesAlQuedarLibre(fecha, franja, ocupadas, zona, duracionClase)
        return resultado.toList()
    }

    /**
     * Las horas de arranque de la franja según cómo ofrece el instructor
     * (bloques, horas de reloj o lo más pegado), cada una con el hueco más
     * corto que se tolera después de ella (ver [cantidadesSinHuecoMuerto]).
     * [bloqueMinutos] > 0 activa los bloques.
     */
    private fun arranquesDeLaFranja(
        fecha: LocalDate,
        franja: FranjaHoraria,
        ocupadas: List<LongRange>,
        zona: ZoneId,
        duracionClase: Int,
        pasoInicioMinutos: Int,
        bloqueMinutos: Int,
        margenMinutos: Int
    ): Map<LocalTime, Int> = when {
        bloqueMinutos > 0 -> BloquesAgenda.arranques(
            desde = millisDe(fecha, franja.inicio, zona),
            hasta = millisDe(fecha, franja.fin, zona),
            ocupadas = ocupadas,
            bloqueMinutos = bloqueMinutos,
            margenMinutos = margenMinutos
        ).mapKeys { (millis, _) -> Instant.ofEpochMilli(millis).atZone(zona).toLocalTime() }
        pasoInicioMinutos > 0 ->
            arranquesEnPunto(fecha, franja, ocupadas, zona, duracionClase, pasoInicioMinutos)
                .associateWith { pasoInicioMinutos }
        else -> arranquesPosibles(fecha, franja, ocupadas, zona, duracionClase)
            .associateWith { 0 }
    }

    /** El momento en que queda libre la agenda después de cada ocupación de [fecha]. */
    private fun arranquesAlQuedarLibre(
        fecha: LocalDate,
        franja: FranjaHoraria,
        ocupadas: List<LongRange>,
        zona: ZoneId,
        duracionClase: Int
    ): List<LocalTime> = ocupadas.mapNotNull { rango ->
        val quedaLibre = Instant.ofEpochMilli(rango.last).atZone(zona)
        // Solo interesan las clases de ESTE día: una que termina pasada la
        // medianoche no abre un arranque en la franja de hoy.
        if (quedaLibre.toLocalDate() != fecha) return@mapNotNull null
        quedaLibre.toLocalTime().takeIf {
            it >= franja.inicio && cabeUnaClase(it, franja, duracionClase)
        }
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

    /** Cada rango congelado como [inicio, fin) en epoch millis. */
    private fun intervalosCongelados(
        rangos: Map<LocalDate, List<FranjaHoraria>>,
        zona: ZoneId
    ): List<LongRange> = rangos.flatMap { (fecha, delDia) ->
        delDia.map { millisDe(fecha, it.inicio, zona)..millisDe(fecha, it.fin, zona) }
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
