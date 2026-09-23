package com.carlostamayo.clasealvolante.ui.calendario

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.ui.Muestras
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class SemanaCalendarioTest {

    private val horario = HorarioSemanal(
        mapOf(DayOfWeek.TUESDAY to listOf(FranjaHoraria.de(6, 0, 13, 0)))
    )
    private val martes = LocalDate.of(2026, 9, 22)

    @Test
    fun `el lunes de la semana`() {
        assertEquals(LocalDate.of(2026, 9, 21), lunesDe(LocalDate.of(2026, 9, 27)))
        assertEquals(LocalDate.of(2026, 9, 21), lunesDe(LocalDate.of(2026, 9, 21)))
    }

    @Test
    fun `marca fuera de horario la clase que se pasa del cierre`() {
        val m = Muestras
        val bloques = bloquesDeSemana(
            listOf(
                m.sesion(m.ana, martes.atTime(11, 30)),   // 11:30–13:00, cabe justo
                m.sesion(m.ana, martes.atTime(12, 0)),    // 12:00–13:30, se sale
                m.sesion(m.ana, martes.atTime(8, 0), estado = EstadoSesion.CANCELADA),
                m.sesion(m.ana, martes.plusWeeks(1).atTime(8, 0))
            ),
            lunesDe(martes),
            horario,
            m.zona
        )
        assertEquals(listOf(false, true), bloques.map { it.fueraDeHorario })
    }

    @Test
    fun `el rango de horas cubre el horario y las clases que se salen`() {
        val m = Muestras
        val bloques = bloquesDeSemana(
            listOf(m.sesion(m.ana, martes.atTime(17, 0))), lunesDe(martes), horario, m.zona
        )
        // Horario 6–13 y una clase de 17:00 a 18:30.
        assertEquals(6 until 19, rangoHoras(horario, bloques))
        assertEquals(6 until 18, rangoHoras(HorarioSemanal(emptyMap()), emptyList()))
    }
}
