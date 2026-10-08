package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import androidx.compose.foundation.layout.Column
import com.carlostamayo.clasealvolante.ui.calendario.CabeceraDiaSeleccionado
import com.carlostamayo.clasealvolante.ui.calendario.CongelarHorasDialog
import com.carlostamayo.clasealvolante.ui.calendario.MesCalendario
import com.carlostamayo.clasealvolante.ui.calendario.SelectorDiaDialog
import com.carlostamayo.clasealvolante.ui.calendario.SemanaCalendario
import com.carlostamayo.clasealvolante.ui.calendario.sugerenciaCongelar
import com.carlostamayo.clasealvolante.ui.calendario.lunesDe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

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

    /** Septiembre de 2026 con los primeros días de octubre al final. */
    @Test
    fun mes() = capturar("calendario_mes") { mesConCabecera(horario) }

    @Test
    fun congelarHoras() = capturar("calendario_congelar_horas") {
        val dia = LocalDate.of(2026, 9, 24)
        CongelarHorasDialog(
            titulo = "Jueves 24 de septiembre",
            rangos = listOf(FranjaHoraria.de(9, 0, 10, 30), FranjaHoraria.de(15, 0, 16, 0)),
            sugerencia = sugerenciaCongelar(horario, dia),
            onAgregar = {},
            onQuitar = {},
            onCerrar = {}
        )
    }

    @Test
    fun congelarHorasEscribiendo() = capturar("calendario_congelar_horas_escribir") {
        val dia = LocalDate.of(2026, 9, 24)
        CongelarHorasDialog(
            titulo = "Jueves 24 de septiembre",
            rangos = emptyList(),
            sugerencia = sugerenciaCongelar(horario, dia),
            onAgregar = {},
            onQuitar = {},
            onCerrar = {}
        )
    }
}

/** Mes y cabecera del día con dos horas congeladas, como en la pestaña Calendario. */
@androidx.compose.runtime.Composable
internal fun mesConCabecera(horario: HorarioSemanal) {
    val dia = LocalDate.of(2026, 9, 24)
    Column {
        MesCalendario(
            mesActual = YearMonth.of(2026, 9),
            diaSeleccionado = dia,
            diasConClases = setOf(dia, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 2)),
            diasBloqueados = setOf(LocalDate.of(2026, 9, 26)),
            onMesAnterior = {},
            onMesSiguiente = {},
            onSeleccionDia = {}
        )
        CabeceraDiaSeleccionado(
            dia = dia,
            nombreFestivo = null,
            cantidadClases = 2,
            bloqueado = false,
            onAlternarBloqueo = {},
            rangosCongelados = listOf(FranjaHoraria.de(9, 0, 10, 30), FranjaHoraria.de(15, 0, 16, 0)),
            onCongelarHoras = {}
        )
    }
}

/** Lo mismo en un celular angosto, donde los botones tienen que bajar de línea. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w340dp-h1000dp-xxhdpi")
class CalendarioAngostoCapturasTest {
    @Test
    fun mes() = capturar("calendario_mes_angosto") {
        mesConCabecera(
            HorarioSemanal(DayOfWeek.entries.associateWith { listOf(FranjaHoraria.de(6, 0, 13, 0)) })
        )
    }

    /** Selector de día al agendar: días de la semana y un día congelado escogido. */
    @Test
    fun selectorDia() = capturar("calendario_selector_dia_angosto") {
        val congelado = LocalDate.of(2026, 10, 8)
        SelectorDiaDialog(
            inicial = congelado,
            diasBloqueados = setOf(congelado, LocalDate.of(2026, 10, 9)),
            diasConClases = setOf(LocalDate.of(2026, 10, 6), congelado),
            onElegir = {},
            onCancelar = {}
        )
    }
}
