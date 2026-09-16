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
    fun `una franja mas corta que una clase no es valida`() {
        // 30 minutos: no cabe ni una clase de 45.
        assertTrue(!FranjaHoraria.de(7, 0, 7, 30).esValida)
        assertNull(FranjaHoraria.deTexto("07:00-07:30"))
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
        assertEquals("1 h 30", LimitesReserva.duracionTexto(2))
        assertEquals("2 h 15", LimitesReserva.duracionTexto(3))
        assertEquals("3 h", LimitesReserva.duracionTexto(4))
        assertEquals("3 h 45", LimitesReserva.duracionTexto(5))
        assertEquals("45 min", LimitesReserva.duracionTexto(1))
    }
}
