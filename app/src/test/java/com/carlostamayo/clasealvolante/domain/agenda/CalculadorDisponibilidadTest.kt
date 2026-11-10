package com.carlostamayo.clasealvolante.domain.agenda

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pruebas del motor que decide qué horas se le ofrecen al alumno en la web.
 *
 * Es la lógica más densa de la app y la que falla en silencio: un error aquí
 * no revienta nada, simplemente le ofrece al alumno una hora que el instructor
 * no puede atender, y eso solo se descubre cuando el alumno llega.
 *
 * Todas las fechas son fijas y la zona horaria explícita para que el resultado
 * no dependa de cuándo ni dónde se corran las pruebas.
 */
class CalculadorDisponibilidadTest {

    private val zona: ZoneId = ZoneId.of("America/Bogota")

    /**
     * Jueves 17 de septiembre de 2026. Se escoge a propósito:
     *  - Es día hábil y NO es festivo en Colombia (septiembre no tiene).
     *  - Día 17 = impar, así que Pico y Placa restringe las placas terminadas
     *    en 6, 7, 8, 9 y 0. Una placa en 1 puede circular; una en 7 no.
     */
    private val jueves: LocalDate = LocalDate.of(2026, 9, 17)

    /** Muy anterior al día de prueba: la anticipación mínima nunca estorba. */
    private val ahoraLejos: Long = millis(jueves.minusDays(30), 0, 0)

    // -----------------------------------------------------------------
    // Generación de slots dentro de la franja
    // -----------------------------------------------------------------

    @Test
    fun `genera un slot cada 45 minutos y descarta el que no alcanza el minimo`() {
        // 07:00–10:00 son 180 min = 4 clases. Los arranques posibles son
        // 07:00, 07:45, 08:30 y 09:15, pero desde 09:15 solo cabe 1 clase y el
        // mínimo son 2, así que ese no se ofrece.
        val slots = calcular(franjas = listOf(FranjaHoraria.de(7, 0, 10, 0)))

        assertEquals(
            listOf(LocalTime.of(7, 0), LocalTime.of(7, 45), LocalTime.of(8, 30)),
            slots.map { it.inicio }
        )
        // Cuántas clases seguidas caben desde cada arranque hasta las 10:00.
        assertEquals(listOf(4, 3, 2), slots.map { it.maxClases })
    }

    @Test
    fun `con clases de 60 minutos la rejilla va de hora en hora`() {
        // 07:00–10:00 = 3 clases de 60. Desde las 09:00 solo cabe 1: no se ofrece.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 10, 0)),
            minutosPorClase = 60
        )

        assertEquals(listOf(LocalTime.of(7, 0), LocalTime.of(8, 0)), slots.map { it.inicio })
        assertEquals(listOf(3, 2), slots.map { it.maxClases })
        assertTrue(slots.all { it.minutosPorClase == 60 })
    }

    @Test
    fun `una clase ya agendada ocupa la duracion con la que se creo`() {
        // Se agendó con clases de 60 (7:00–9:00) y hoy la duración es de 45:
        // con 30 de margen la agenda queda libre desde las 9:30, no desde 8:30.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 7, 0), clases = 2, minutosPorClase = 60))
        )

        assertEquals(LocalTime.of(9, 30), slots.first().inicio)
    }

    // -----------------------------------------------------------------
    // Horas de inicio redondas
    // -----------------------------------------------------------------

    @Test
    fun `en punto y media solo ofrece arranques a las 00 y a las 30`() {
        // 07:00–10:00 con clases de 45: 7:00, 7:30, 8:00, 8:30 (desde 8:30
        // caben justo 2). Nunca 7:45.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 10, 0)),
            pasoInicioMinutos = 30
        )

        assertEquals(
            listOf(LocalTime.of(7, 0), LocalTime.of(7, 30), LocalTime.of(8, 0), LocalTime.of(8, 30)),
            slots.map { it.inicio }
        )
    }

    @Test
    fun `en punto y media ofrece arrancar pegado al fin de la clase anterior`() {
        // Clase de 8:00 con 3 de 45 = termina a las 10:15. Sin margen, la
        // agenda queda libre a las 10:15 y se ofrece aunque no sea redonda.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(8, 0, 14, 0)),
            sesiones = listOf(sesion(millis(jueves, 8, 0), clases = 3)),
            margenMinutos = 0,
            pasoInicioMinutos = 30
        )
        val inicios = slots.map { it.inicio }

        assertEquals(LocalTime.of(10, 15), inicios.first())
        // Fuera de ese arranque pegado, todo sigue en :00 y :30.
        assertTrue(inicios.drop(1).all { it.minute % 30 == 0 })
    }

    @Test
    fun `el arranque pegado cuenta el margen del instructor`() {
        // Clase de 9:00 a 10:30 (2 de 45) + 45 de margen = libre a las 11:15.
        val franjas = listOf(FranjaHoraria.de(9, 0, 14, 0))
        val sesiones = listOf(sesion(millis(jueves, 9, 0), clases = 2))

        val redondo = calcular(
            franjas = franjas, sesiones = sesiones, margenMinutos = 45, pasoInicioMinutos = 30
        )
        assertEquals(LocalTime.of(11, 15), redondo.first().inicio)
        assertTrue(redondo.drop(1).all { it.inicio.minute % 30 == 0 })
    }

    @Test
    fun `solo en punto arranca en la primera hora redonda de la franja`() {
        // La franja arranca a las 7:15: la primera hora en punto es las 8:00.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 15, 12, 0)),
            pasoInicioMinutos = 60
        )

        assertEquals(LocalTime.of(8, 0), slots.first().inicio)
        assertTrue(slots.all { it.inicio.minute == 0 })
    }

    @Test
    fun `el paso de inicio desconocido cae al predeterminado`() {
        assertEquals(30, HorarioSemanal.pasoInicioValido(7))
        assertEquals(0, HorarioSemanal.pasoInicioValido(0))
        assertEquals(60, HorarioSemanal.pasoInicioValido(60))
    }

    @Test
    fun `una franja donde no cabe el minimo no ofrece nada`() {
        // 60 minutos: cabe una clase de 45, pero la reserva mínima son 2.
        val slots = calcular(franjas = listOf(FranjaHoraria.de(7, 0, 8, 0)))

        assertTrue(slots.isEmpty())
    }

    @Test
    fun `las clases nunca se pasan del fin de la franja`() {
        val fin = LocalTime.of(11, 30)
        val slots = calcular(franjas = listOf(FranjaHoraria(LocalTime.of(7, 0), fin)))

        slots.forEach { slot ->
            val finReal = slot.finMaximo
            assertTrue("$finReal se pasa de $fin", finReal <= fin)
        }
    }

    @Test
    fun `sin tope por dia se ofrece toda la jornada que quepa`() {
        // De 7:00 a 8:00 p.m. caben 17 clases de 45 min y se ofrecen todas.
        val slots = calcular(franjas = listOf(FranjaHoraria.de(7, 0, 20, 0)))

        assertEquals(17, slots.maxOf { it.maxClases })
    }

    @Test
    fun `un dia congelado no ofrece nada aunque tenga franjas libres`() {
        val franjas = listOf(FranjaHoraria.de(7, 0, 12, 0))
        // Sin congelar hay slots; congelado no se ofrece ni uno.
        assertTrue(calcular(franjas = franjas).isNotEmpty())

        val slots = calcular(franjas = franjas, diasBloqueados = setOf(jueves))

        assertTrue(slots.isEmpty())
    }

    @Test
    fun `congelar un dia no afecta a los demas`() {
        val slots = CalculadorDisponibilidad.calcular(
            desde = jueves,
            diasHaciaAdelante = 2,
            horario = HorarioSemanal(
                mapOf(
                    jueves.dayOfWeek to listOf(FranjaHoraria.de(7, 0, 12, 0)),
                    jueves.plusDays(1).dayOfWeek to listOf(FranjaHoraria.de(7, 0, 12, 0))
                )
            ),
            // Dos placas de dígito opuesto para que el Pico y Placa no deje
            // sin vehículo al viernes (día par) ni al jueves (impar).
            vehiculos = listOf(carro("ABC101"), carro("ABC107", id = 2)),
            sesiones = emptyList(),
            ciudad = "Bogotá",
            zona = zona,
            ahoraMillis = ahoraLejos,
            anticipacionMinimaHoras = 3,
            margenMinutos = 30,
            diasBloqueados = setOf(jueves)
        )

        assertEquals(setOf(jueves.plusDays(1)), slots.map { it.fecha }.toSet())
    }

    @Test
    fun `un dia sin franjas no ofrece nada`() {
        val slots = CalculadorDisponibilidad.calcular(
            desde = jueves,
            diasHaciaAdelante = 1,
            // El horario solo tiene lunes; el día de prueba es jueves.
            horario = HorarioSemanal(
                mapOf(DayOfWeek.MONDAY to listOf(FranjaHoraria.de(7, 0, 12, 0)))
            ),
            vehiculos = listOf(carro("ABC101")),
            sesiones = emptyList(),
            ciudad = "Bogotá",
            zona = zona,
            ahoraMillis = ahoraLejos,
            anticipacionMinimaHoras = 3,
            margenMinutos = 30
        )

        assertTrue(slots.isEmpty())
    }

    // -----------------------------------------------------------------
    // Choques con clases ya agendadas
    // -----------------------------------------------------------------

    @Test
    fun `una clase agendada bloquea su franja y el margen a lado y lado`() {
        // Clase de 9:00 a 10:30 con 30 min de margen ⇒ queda ocupado 8:30–11:00.
        // Desde las 7:00 solo caben 2 clases (7:00–8:30) antes de topar.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            sesiones = listOf(sesion(millis(jueves, 9, 0), clases = 2)),
            margenMinutos = 30
        )

        assertEquals(listOf(LocalTime.of(7, 0)), slots.map { it.inicio })
        assertEquals(2, slots.single().maxClases)
    }

    @Test
    fun `sin margen se puede agendar pegado a la clase anterior`() {
        // Misma clase de 9:00 a 10:30, pero sin margen: 10:30 queda libre.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            sesiones = listOf(sesion(millis(jueves, 9, 0), clases = 2)),
            margenMinutos = 0
        )

        val inicios = slots.map { it.inicio }
        // 7:00 + 2 clases = 8:30 dejaría 30 min muertos antes de las 9:00;
        // 7:30 llega pegado.
        assertTrue("no debería ofrecer 7:00", LocalTime.of(7, 0) !in inicios)
        assertTrue("debería ofrecer 7:30", LocalTime.of(7, 30) in inicios)
        assertTrue("debería ofrecer 10:30", LocalTime.of(10, 30) in inicios)
        // Y nada que se monte sobre la clase existente.
        assertTrue(
            "no debería ofrecer 9:00",
            LocalTime.of(9, 0) !in inicios
        )
    }

    @Test
    fun `se ofrece un arranque justo cuando termina la clase anterior`() {
        // La rejilla desde las 7:00 va 7:00, 7:45, 8:30… y nunca cae en 10:45.
        // Sin el arranque extra al terminar la clase (10:15 + 30 de margen),
        // se perderían 30 minutos de agenda en cada corte.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 14, 0)),
            // Clase de 9:00 a 10:15 (una sola clase de 45 min... son 45,
            // así que 9:00–9:45) más 30 de margen ⇒ libre desde las 10:15.
            sesiones = listOf(sesion(millis(jueves, 9, 0), clases = 1)),
            margenMinutos = 30
        )

        assertTrue(
            "debería ofrecer las 10:15, justo cuando queda libre",
            LocalTime.of(10, 15) in slots.map { it.inicio }
        )
    }

    @Test
    fun `una clase cancelada libera su franja`() {
        val franjas = listOf(FranjaHoraria.de(7, 0, 12, 0))
        val cancelada = sesion(
            millis(jueves, 9, 0),
            clases = 2,
            estado = EstadoSesion.CANCELADA
        )

        val conCancelada = calcular(franjas = franjas, sesiones = listOf(cancelada))
        val sinNada = calcular(franjas = franjas, sesiones = emptyList())

        assertEquals(sinNada.map { it.inicio }, conCancelada.map { it.inicio })
    }

    // -----------------------------------------------------------------
    // Anticipación mínima
    // -----------------------------------------------------------------

    @Test
    fun `no se puede apartar para dentro de menos de la anticipacion minima`() {
        // Son las 8:00 a. m. del mismo jueves y se piden 3 horas de
        // anticipación: todo lo anterior a las 11:00 queda descartado.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 20, 0)),
            ahoraMillis = millis(jueves, 8, 0),
            anticipacionMinimaHoras = 3
        )

        assertTrue(
            "no debería ofrecer nada antes de las 11:00",
            slots.all { it.inicio >= LocalTime.of(11, 0) }
        )
    }

    // -----------------------------------------------------------------
    // Pico y Placa y modos de oferta
    // -----------------------------------------------------------------

    @Test
    fun `el carro en pico y placa no se ofrece`() {
        // Día 17 (impar) restringe las placas terminadas en 6-9 y 0.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            vehiculos = listOf(carro("ABC107"))
        )

        assertTrue(slots.isEmpty())
    }

    @Test
    fun `con dos carros se usa el que si puede circular`() {
        val restringido = carro("ABC107", id = 1)
        val libre = carro("XYZ101", id = 2)

        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            vehiculos = listOf(restringido, libre)
        )

        assertTrue(slots.isNotEmpty())
        assertTrue(
            "debería asignar siempre el carro sin restricción",
            slots.all { it.placa == "XYZ101" }
        )
    }

    @Test
    fun `la moto de respaldo no sale si el carro puede circular`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            vehiculos = listOf(carro("ABC101"), moto("MOT107")),
            modoPorTipo = mapOf(
                TipoVehiculo.CARRO to ModoOferta.SIEMPRE,
                TipoVehiculo.MOTO to ModoOferta.SOLO_DE_RESPALDO
            )
        )

        assertTrue(slots.isNotEmpty())
        assertTrue(
            "solo debería ofrecer carro",
            slots.all { it.tipo == TipoVehiculo.CARRO }
        )
    }

    @Test
    fun `la moto de respaldo toma el relevo cuando el carro esta restringido`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            // Carro terminado en 7: restringido el día 17.
            vehiculos = listOf(carro("ABC107"), moto("MOT107")),
            modoPorTipo = mapOf(
                TipoVehiculo.CARRO to ModoOferta.SIEMPRE,
                TipoVehiculo.MOTO to ModoOferta.SOLO_DE_RESPALDO
            )
        )

        assertTrue(slots.isNotEmpty())
        assertTrue(
            "solo debería ofrecer moto",
            slots.all { it.tipo == TipoVehiculo.MOTO }
        )
    }

    @Test
    fun `el tipo marcado como nunca no se ofrece jamas`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            vehiculos = listOf(carro("ABC101"), moto("MOT101")),
            modoPorTipo = mapOf(
                TipoVehiculo.CARRO to ModoOferta.NUNCA,
                TipoVehiculo.MOTO to ModoOferta.SIEMPRE
            )
        )

        assertTrue(slots.isNotEmpty())
        assertTrue(slots.all { it.tipo == TipoVehiculo.MOTO })
    }

    @Test
    fun `sin vehiculos no hay nada que ofrecer`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 12, 0)),
            vehiculos = emptyList()
        )

        assertTrue(slots.isEmpty())
    }

    // -----------------------------------------------------------------
    // Ayudas
    // -----------------------------------------------------------------

    /**
     * Invoca el calculador con valores por defecto sensatos para un solo día
     * (el jueves de prueba), dejando que cada test sobreescriba solo lo que le
     * interesa.
     */
    @Test
    fun `un rango congelado no se ofrece y la agenda sigue justo despues`() {
        // Franja 12:00–16:00 con 13:00–14:00 congelado. De 12:00 solo caben
        // 13:00 → 1 clase (< mínimo). Desde las 14:00, sin margen, caben 2
        // clases de 45 hasta las 15:30.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(12, 0, 16, 0)),
            rangosCongelados = mapOf(jueves to listOf(FranjaHoraria.de(13, 0, 14, 0)))
        )

        assertTrue(slots.none { s ->
            val fin = s.inicio.plusMinutes(s.maxClases * 45L)
            s.inicio < LocalTime.of(14, 0) && fin > LocalTime.of(13, 0)
        })
        assertEquals(LocalTime.of(14, 0), slots.first().inicio)
        assertEquals(2, slots.first().maxClases)
    }

    @Test
    fun `varios rangos congelados el mismo dia se respetan todos`() {
        // 7:00–13:00 con 8:30–9:00 y 11:15–13:00 congelados.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            rangosCongelados = mapOf(
                jueves to listOf(FranjaHoraria.de(8, 30, 9, 0), FranjaHoraria.de(11, 15, 13, 0))
            ),
            pasoInicioMinutos = 30
        )
        val congelados = listOf(LocalTime.of(8, 30) to LocalTime.of(9, 0), LocalTime.of(11, 15) to LocalTime.of(13, 0))
        assertTrue(slots.isNotEmpty())
        assertTrue(slots.all { s ->
            s.cantidades.all { n ->
                val fin = s.inicio.plusMinutes(n * 45L)
                congelados.none { (d, h) -> s.inicio < h && fin > d }
            }
        })
    }

    // -----------------------------------------------------------------
    // Huecos muertos (solo para lo que aparta el alumno en la web)
    // -----------------------------------------------------------------

    @Test
    fun `con clase a las 11 30 no ofrece de 9 30 a 11 porque quedan 30 min muertos`() {
        // Clases de 45, mínimo 2, horas en punto y media, sin margen.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 11, 30), clases = 2)),
            margenMinutos = 0,
            pasoInicioMinutos = 30
        )
        val porHora = slots.associate { it.inicio to it.cantidades }

        assertTrue(LocalTime.of(9, 30) !in porHora)
        // De 10:00 a 11:30 queda pegada a la otra clase: sirve.
        assertEquals(listOf(2), porHora[LocalTime.of(10, 0)])
        // Desde las 8:00: 2 deja 2 h libres (sirve); 3 deja 1 h 15 y 4 deja
        // 30 min, donde no cabe otra reserva de 2 clases.
        assertEquals(listOf(2), porHora[LocalTime.of(8, 0)])
        // Desde las 7:00: 2, 3 y 4 dejan 1 h 30 o más; 5 dejaría 45 min
        // muertos; 6 llega justo a las 11:30.
        assertEquals(listOf(2, 3, 4, 6), porHora[LocalTime.of(7, 0)])
    }

    @Test
    fun `con clases de 1 hora no ofrece de 9 a 11 si hay clase a las 11 30`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 11, 30), clases = 1, minutosPorClase = 60)),
            margenMinutos = 0,
            minutosPorClase = 60,
            pasoInicioMinutos = 30
        )
        val porHora = slots.associate { it.inicio to it.cantidades }

        assertTrue(LocalTime.of(9, 0) !in porHora)
        assertEquals(listOf(2), porHora[LocalTime.of(9, 30)])
    }

    @Test
    fun `no ofrece arrancar dejando un hueco muerto despues de otra clase`() {
        // Clase de 7:00 a 8:30. Arrancar a las 9:00 deja 30 min muertos; a
        // las 8:30 queda pegada y a las 10:00 deja 1 h 30 (cabe otra reserva).
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 7, 0), clases = 2)),
            margenMinutos = 0,
            pasoInicioMinutos = 30
        )
        val inicios = slots.map { it.inicio }

        assertTrue(LocalTime.of(8, 30) in inicios)
        assertTrue(LocalTime.of(9, 0) !in inicios)
        assertTrue(LocalTime.of(9, 30) !in inicios)
        assertTrue(LocalTime.of(10, 0) in inicios)
    }

    @Test
    fun `el rato que impone el redondeo de la hora de inicio se tolera`() {
        // Con 15 de margen la otra clase "ocupa" desde las 11:15; nada que
        // arranque en punto o y media termina justo ahí. 9:30 + 2 clases =
        // 11:00 deja 15 min, más cortos que el paso de 30: se ofrece.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 11, 30), clases = 2)),
            margenMinutos = 15,
            pasoInicioMinutos = 30
        )

        assertEquals(listOf(2), slots.first { it.inicio == LocalTime.of(9, 30) }.cantidades)
    }

    @Test
    fun `con minimo de 1 clase se ofrece una sola y el hueco muerto es menor a una clase`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 11, 30), clases = 2)),
            margenMinutos = 0,
            pasoInicioMinutos = 30,
            minClases = 1
        )
        val porHora = slots.associate { it.inicio to it.cantidades }

        // 10:45 no está en la rejilla de :00/:30; de 10:30 cabe 1 (hasta 11:15)
        // pero deja 15 min (< paso): se tolera.
        assertEquals(listOf(1), porHora[LocalTime.of(10, 30)])
        // Desde las 9:30: 1 clase deja 1 h 15 (cabe otra), 2 deja 30 (muerto).
        assertEquals(listOf(1), porHora[LocalTime.of(9, 30)])
        // Pero caben 2 sin chocar: eso es lo que sirve para mover una clase.
        assertEquals(2, slots.first { it.inicio == LocalTime.of(9, 30) }.cabenClases)
    }

    @Test
    fun `cambiar cuantas clases en su lugar solo lo frena un choque`() {
        // La del alumno: 9:00, 2 clases. Otra clase a las 12:00, sin margen.
        // Caben hasta 4 (hasta las 12:00). 3 deja 45 min libres, pero en un
        // cambio eso no lo bloquea: mejor que cambie a que cancele.
        val propia = sesion(millis(jueves, 9, 0), clases = 2, id = 1)
        val otra = sesion(millis(jueves, 12, 0), clases = 1, id = 2)

        val cantidades = CalculadorDisponibilidad.cantidadesEnSuLugar(
            sesion = propia,
            horario = HorarioSemanal(mapOf(jueves.dayOfWeek to listOf(FranjaHoraria.de(7, 0, 13, 0)))),
            sesiones = listOf(propia, otra),
            zona = zona,
            margenMinutos = 0,
            pasoInicioMinutos = 30
        )

        assertEquals(listOf(2, 3, 4), cantidades)
    }

    @Test
    fun `puede moverse dentro de su propia clase, que no cuenta como ocupada`() {
        // 4 clases a las 14:30 (hasta las 17:30), franja hasta las 18:00 y
        // nada más ese día: 2 clases a las 15:30 (hasta las 17:00) sirve.
        val propia = sesion(millis(jueves, 14, 30), clases = 4)

        val horas = CalculadorDisponibilidad.horasEnSuDia(
            sesion = propia,
            horario = HorarioSemanal(mapOf(jueves.dayOfWeek to listOf(FranjaHoraria.de(13, 0, 18, 0)))),
            sesiones = listOf(propia),
            zona = zona,
            margenMinutos = 15,
            noAntesDeMillis = ahoraLejos,
            pasoInicioMinutos = 30
        )

        assertTrue(2 in horas.getValue(LocalTime.of(15, 30)))
        assertEquals(listOf(2, 3, 4), horas[LocalTime.of(14, 30)])
    }

    @Test
    fun `moverse dentro del dia no puede pisar otra clase`() {
        // Otra clase de 13:00 a 14:30 (sin margen) y la propia a las 14:30.
        // A las 15:00 sirve aunque deje 30 min libres; a las 16:30 caben
        // máximo 2 porque la franja cierra a las 18:00.
        val otra = sesion(millis(jueves, 13, 0), clases = 2, id = 2)
        val propia = sesion(millis(jueves, 14, 30), clases = 4, id = 1)

        val horas = CalculadorDisponibilidad.horasEnSuDia(
            sesion = propia,
            horario = HorarioSemanal(mapOf(jueves.dayOfWeek to listOf(FranjaHoraria.de(13, 0, 18, 0)))),
            sesiones = listOf(otra, propia),
            zona = zona,
            margenMinutos = 0,
            noAntesDeMillis = ahoraLejos,
            pasoInicioMinutos = 30
        )

        assertEquals(listOf(2, 3, 4), horas[LocalTime.of(15, 0)])
        assertEquals(listOf(2), horas[LocalTime.of(16, 30)])
        assertTrue(LocalTime.of(14, 0) !in horas)
    }

    @Test
    fun `una clase fuera del horario no se puede cambiar de cantidad desde la web`() {
        val propia = sesion(millis(jueves, 18, 0), clases = 2)

        val cantidades = CalculadorDisponibilidad.cantidadesEnSuLugar(
            sesion = propia,
            horario = HorarioSemanal(mapOf(jueves.dayOfWeek to listOf(FranjaHoraria.de(7, 0, 13, 0)))),
            sesiones = listOf(propia),
            zona = zona,
            margenMinutos = 0
        )

        assertTrue(cantidades.isEmpty())
    }

    // -----------------------------------------------------------------
    // Agenda por bloques
    // -----------------------------------------------------------------

    @Test
    fun `por bloques de 7 a 1 con 2 clases de 45 ofrece 7, 8 30, 10 y 11 30`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            margenMinutos = 0,
            porBloques = true
        )

        assertEquals(
            listOf(LocalTime.of(7, 0), LocalTime.of(8, 30), LocalTime.of(10, 0), LocalTime.of(11, 30)),
            slots.map { it.inicio }
        )
        // Desde cada bloque se pueden pedir más clases: el bloque solo se corre.
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8), slots.first().cantidades)
        assertEquals(listOf(2), slots.last().cantidades)
    }

    @Test
    fun `por bloques si el alumno aparta 3 clases los bloques siguientes se corren`() {
        // 7:00 + 3 × 45 = 9:15 → 9:15, 10:45 (y 12:15 + 1 h 30 ya no cabe).
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            sesiones = listOf(sesion(millis(jueves, 7, 0), clases = 3)),
            margenMinutos = 0,
            porBloques = true
        )

        assertEquals(listOf(LocalTime.of(9, 15), LocalTime.of(10, 45)), slots.map { it.inicio })
    }

    @Test
    fun `por bloques el margen va entre bloque y bloque`() {
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 13, 0)),
            margenMinutos = 30,
            porBloques = true
        )

        assertEquals(
            listOf(LocalTime.of(7, 0), LocalTime.of(9, 0), LocalTime.of(11, 0)),
            slots.map { it.inicio }
        )
    }

    @Test
    fun `por bloques no deja un hueco mayor al sobrante antes de otra clase`() {
        // Clase a mano a las 10:15: de 7:00 caben 2 bloques y sobran 15 min.
        // Desde 8:30 sirven 2 clases (sobran esos 15). Desde 7:00, 3 clases
        // dejarían 1 h muerta: no se ofrecen; 4 dejan los mismos 15 min.
        val slots = calcular(
            franjas = listOf(FranjaHoraria.de(7, 0, 14, 0)),
            sesiones = listOf(sesion(millis(jueves, 10, 15), clases = 2)),
            margenMinutos = 0,
            porBloques = true
        )

        val siete = slots.first { it.inicio == LocalTime.of(7, 0) }
        assertEquals(listOf(2, 4), siete.cantidades)
        val ochoYMedia = slots.first { it.inicio == LocalTime.of(8, 30) }
        assertEquals(listOf(2), ochoYMedia.cantidades)
        // Después de la clase (11:45) el bloque arranca pegado.
        assertEquals(LocalTime.of(11, 45), slots.last().inicio)
    }

    @Test
    fun `bloques de ejemplo de una franja`() {
        val bloques = BloquesAgenda.deLaFranja(FranjaHoraria.de(7, 0, 13, 0), 90, 0)

        assertEquals(
            listOf(
                FranjaHoraria.de(7, 0, 8, 30), FranjaHoraria.de(8, 30, 10, 0),
                FranjaHoraria.de(10, 0, 11, 30), FranjaHoraria.de(11, 30, 13, 0)
            ),
            bloques
        )
    }

    private fun calcular(
        franjas: List<FranjaHoraria>,
        vehiculos: List<VehiculoEntity> = listOf(carro("ABC101")),
        sesiones: List<SesionEntity> = emptyList(),
        margenMinutos: Int = 30,
        ahoraMillis: Long = ahoraLejos,
        anticipacionMinimaHoras: Long = 3,
        modoPorTipo: Map<TipoVehiculo, ModoOferta> = emptyMap(),
        diasBloqueados: Set<LocalDate> = emptySet(),
        minutosPorClase: Int = 45,
        rangosCongelados: Map<LocalDate, List<FranjaHoraria>> = emptyMap(),
        pasoInicioMinutos: Int = 0,
        minClases: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
        porBloques: Boolean = false
    ) = CalculadorDisponibilidad.calcular(
        desde = jueves,
        diasHaciaAdelante = 1,
        horario = HorarioSemanal(mapOf(jueves.dayOfWeek to franjas)),
        vehiculos = vehiculos,
        sesiones = sesiones,
        ciudad = "Bogotá",
        zona = zona,
        ahoraMillis = ahoraMillis,
        anticipacionMinimaHoras = anticipacionMinimaHoras,
        margenMinutos = margenMinutos,
        modoPorTipo = modoPorTipo,
        diasBloqueados = diasBloqueados,
        rangosCongelados = rangosCongelados,
        minClasesPorReserva = minClases,
        minutosPorClase = minutosPorClase,
        pasoInicioMinutos = pasoInicioMinutos,
        porBloques = porBloques
    )

    private fun millis(fecha: LocalDate, hora: Int, minuto: Int): Long =
        fecha.atTime(hora, minuto).atZone(zona).toInstant().toEpochMilli()

    private fun carro(placa: String, id: Long = 1) =
        VehiculoEntity(id = id, tipo = TipoVehiculo.CARRO, placa = placa)

    private fun moto(placa: String, id: Long = 2) =
        VehiculoEntity(id = id, tipo = TipoVehiculo.MOTO, placa = placa)

    private fun sesion(
        inicioMillis: Long,
        clases: Int,
        estado: EstadoSesion = EstadoSesion.PROGRAMADA,
        minutosPorClase: Int = 45,
        id: Long = 1
    ) = SesionEntity(
        id = id,
        alumnoId = 1,
        vehiculoId = 1,
        fechaInicio = inicioMillis,
        numeroClases = clases,
        minutosPorClase = minutosPorClase,
        estado = estado
    )
}
