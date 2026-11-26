package com.carlostamayo.clasealvolante.domain.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Pruebas de la serialización del horario semanal.
 *
 * El horario se guarda como texto plano en SharedPreferences. Si el formato se
 * rompe, el instructor pierde su configuración sin enterarse, así que se
 * verifica el viaje de ida y vuelta y que los datos corruptos no tumben la
 * lectura entera.
 */
class HorarioSemanalTest {

    @Test
    fun `el horario sobrevive el viaje de ida y vuelta`() {
        val original = HorarioSemanal(
            mapOf(
                DayOfWeek.TUESDAY to listOf(
                    FranjaHoraria.de(7, 0, 13, 0),
                    FranjaHoraria.de(14, 30, 17, 30)
                ),
                DayOfWeek.SATURDAY to listOf(FranjaHoraria.de(8, 0, 12, 0))
            )
        )

        val reconstruido = HorarioSemanal.deTexto(original.aTexto())

        assertEquals(original.franjasDe(DayOfWeek.TUESDAY), reconstruido.franjasDe(DayOfWeek.TUESDAY))
        assertEquals(original.franjasDe(DayOfWeek.SATURDAY), reconstruido.franjasDe(DayOfWeek.SATURDAY))
        assertTrue(reconstruido.franjasDe(DayOfWeek.MONDAY).isEmpty())
    }

    @Test
    fun `los dias sin franjas no se escriben`() {
        val soloMartes = HorarioSemanal(
            mapOf(DayOfWeek.TUESDAY to listOf(FranjaHoraria.de(7, 0, 13, 0)))
        )

        assertEquals("TUESDAY=07:00-13:00", soloMartes.aTexto())
    }

    @Test
    fun `una franja corrupta se descarta sin tumbar el resto del dia`() {
        val leido = HorarioSemanal.deTexto("TUESDAY=07:00-13:00,basura,14:30-17:30")

        assertEquals(
            listOf(FranjaHoraria.de(7, 0, 13, 0), FranjaHoraria.de(14, 30, 17, 30)),
            leido.franjasDe(DayOfWeek.TUESDAY)
        )
    }

    @Test
    fun `un dia con nombre invalido se ignora`() {
        val leido = HorarioSemanal.deTexto("LUNEEES=07:00-13:00;FRIDAY=08:00-12:00")

        assertTrue(leido.franjasDe(DayOfWeek.MONDAY).isEmpty())
        assertEquals(listOf(FranjaHoraria.de(8, 0, 12, 0)), leido.franjasDe(DayOfWeek.FRIDAY))
    }

    @Test
    fun `un texto vacio produce un horario vacio`() {
        assertTrue(HorarioSemanal.deTexto("").estaVacio())
    }

    @Test
    fun `las franjas salen ordenadas por hora de inicio`() {
        val desordenado = HorarioSemanal(
            mapOf(
                DayOfWeek.TUESDAY to listOf(
                    FranjaHoraria.de(14, 30, 17, 30),
                    FranjaHoraria.de(7, 0, 13, 0)
                )
            )
        )

        assertEquals(
            listOf(LocalTime.of(7, 0), LocalTime.of(14, 30)),
            desordenado.franjasDe(DayOfWeek.TUESDAY).map { it.inicio }
        )
    }

    @Test
    fun `una franja mas corta que la clase mas corta no es valida`() {
        // 20 minutos: no cabe ni la clase más corta que se puede configurar.
        assertTrue(!FranjaHoraria.de(7, 0, 7, 20).esValida)
        assertNull(FranjaHoraria.deTexto("07:00-07:20"))
    }

    @Test
    fun `una franja al reves no es valida`() {
        assertTrue(!FranjaHoraria.de(13, 0, 7, 0).esValida)
        assertNull(FranjaHoraria.deTexto("13:00-07:00"))
    }

    @Test
    fun `el horario predeterminado tiene el lunes libre`() {
        assertTrue(HorarioSemanal.PREDETERMINADO.franjasDe(DayOfWeek.MONDAY).isEmpty())
        assertTrue(HorarioSemanal.PREDETERMINADO.franjasDe(DayOfWeek.TUESDAY).isNotEmpty())
    }

    @Test
    fun `la duracion se muestra en horas y minutos`() {
        assertEquals("1 h 30", LimitesReserva.duracionTexto(2, 45))
        assertEquals("2 h 15", LimitesReserva.duracionTexto(3, 45))
        assertEquals("3 h", LimitesReserva.duracionTexto(4, 45))
        assertEquals("3 h 45", LimitesReserva.duracionTexto(5, 45))
        assertEquals("45 min", LimitesReserva.duracionTexto(1, 45))
    }

    @Test
    fun `la duracion respeta los minutos por clase configurados`() {
        assertEquals("2 h", LimitesReserva.duracionTexto(2, 60))
        assertEquals("1 h 40", LimitesReserva.duracionTexto(2, 50))
    }

    @Test
    fun `una clase que se sale del horario no cabe`() {
        val horario = HorarioSemanal(
            mapOf(DayOfWeek.TUESDAY to listOf(FranjaHoraria.de(6, 0, 13, 0)))
        )
        // 12:00 a 13:30 se pasa de la 1:00 p. m.
        assertTrue(!horario.cabeEnHorario(DayOfWeek.TUESDAY, LocalTime.of(12, 0), 90))
        // 11:30 a 13:00 termina justo al cierre.
        assertTrue(horario.cabeEnHorario(DayOfWeek.TUESDAY, LocalTime.of(11, 30), 90))
        // Antes de abrir tampoco.
        assertTrue(!horario.cabeEnHorario(DayOfWeek.TUESDAY, LocalTime.of(5, 30), 90))
        // El lunes no hay franja.
        assertTrue(!horario.cabeEnHorario(DayOfWeek.MONDAY, LocalTime.of(8, 0), 90))
    }

    @Test
    fun `con 5 restantes no se ofrecen 4 clases porque sobraria una`() {
        assertEquals(listOf(2, 3, 5), LimitesReserva.cantidadesPermitidas(5, restantes = 5))
    }

    @Test
    fun `con 4 restantes se aparta 2 o 4 pero no 3`() {
        assertEquals(listOf(2, 4), LimitesReserva.cantidadesPermitidas(5, restantes = 4))
    }

    @Test
    fun `con 3 restantes solo se apartan las 3 juntas`() {
        assertEquals(listOf(3), LimitesReserva.cantidadesPermitidas(5, restantes = 3))
        // Si en el hueco solo caben 2, no hay nada que ofrecer.
        assertTrue(LimitesReserva.cantidadesPermitidas(2, restantes = 3).isEmpty())
    }

    @Test
    fun `sin paquete definido no se filtra nada`() {
        assertEquals(listOf(2, 3, 4, 5), LimitesReserva.cantidadesPermitidas(5, restantes = null))
    }

    @Test
    fun `apartar mas de lo que queda no deja saldo agendable`() {
        assertTrue(!LimitesReserva.dejaSaldoAgendable(3, restantes = 2))
        assertTrue(LimitesReserva.dejaSaldoAgendable(2, restantes = 2))
        assertTrue(!LimitesReserva.dejaSaldoAgendable(2, restantes = 3))
    }

    @Test
    fun `el tope diario arranca en el minimo por reserva y llega a 5`() {
        assertEquals(listOf(0, 2, 3, 4, 5), LimitesReserva.opcionesTopeDiario(2))
        assertEquals(listOf(0, 1, 2, 3, 4, 5), LimitesReserva.opcionesTopeDiario(1))
        assertEquals(listOf(0, 4, 5), LimitesReserva.opcionesTopeDiario(4))
    }

    @Test
    fun `un tope diario menor que el minimo sube al minimo`() {
        assertEquals(3, LimitesReserva.topeDiarioValido(2, minimo = 3))
        assertEquals(4, LimitesReserva.topeDiarioValido(4, minimo = 2))
        assertEquals(LimitesReserva.SIN_TOPE_DIARIO, LimitesReserva.topeDiarioValido(0, minimo = 2))
        assertEquals(LimitesReserva.SIN_TOPE_DIARIO, LimitesReserva.topeDiarioValido(9, minimo = 2))
    }

    @Test
    fun `el tope diario suma lo que ya tiene ese dia`() {
        assertTrue(!LimitesReserva.superaTopeDiario(yaTiene = 2, nuevas = 2, tope = 4))
        assertTrue(LimitesReserva.superaTopeDiario(yaTiene = 2, nuevas = 3, tope = 4))
        assertTrue(!LimitesReserva.superaTopeDiario(yaTiene = 10, nuevas = 10, tope = 0))
    }
}
