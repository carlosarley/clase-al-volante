package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.ui.calendario.SemanaCalendario
import com.carlostamayo.clasealvolante.ui.calendario.lunesDe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h1100dp-xxhdpi")
class CalendarioCapturasTest {

    private val manana = listOf(FranjaHoraria.de(6, 0, 13, 0), FranjaHoraria.de(14, 30, 17, 30))
    private val horario = HorarioSemanal(
        DayOfWeek.entries.filter { it != DayOfWeek.MONDAY && it != DayOfWeek.SUNDAY }
            .associateWith { manana }
    )

    @Test
    fun semana() = capturar("calendario_semana") {
        val hoy = Muestras.ahora.toLocalDate()
        val lunes = lunesDe(hoy)
        val m = Muestras
        val sesiones = m.sesionesDelDia + listOf(
            m.sesion(m.julian, lunes.plusDays(1).atTime(7, 0), tipo = TipoVehiculo.MOTO, estado = EstadoSesion.TOMADA),
            m.sesion(m.sofia, lunes.plusDays(1).atTime(12, 0)), // se sale: 12:00–13:30
            m.sesion(m.ana, lunes.plusDays(3).atTime(8, 15), clases = 3),
            m.sesion(m.julian, lunes.plusDays(4).atTime(15, 0), tipo = TipoVehiculo.MOTO),
            m.sesion(m.sofia, lunes.plusDays(5).atTime(9, 0), clases = 4)
        )
        SemanaCalendario(
            lunes = lunes,
            hoy = hoy,
            diaSeleccionado = hoy,
            horario = horario,
            sesiones = sesiones,
            diasBloqueados = setOf(lunes.plusDays(6)),
            onSemanaAnterior = {},
            onSemanaSiguiente = {},
            onSeleccionDia = {}
        )
    }
}
