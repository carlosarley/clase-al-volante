package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.ModoOferta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

/** Lo que guarda el teléfono para el respaldo en la nube del horario y los días congelados. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PreferenciasAgendaTest {

    private lateinit var context: Context

    @Before
    fun limpiar() {
        context = RuntimeEnvironment.getApplication()
        listOf("preferencias_horario", "dias_bloqueados").forEach {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test
    fun rangos_congelados_se_guardan_y_entienden_el_formato_viejo_de_horas() {
        val jueves = LocalDate.of(2099, 10, 8)
        // Formato viejo: la hora 13 congelaba de 1:00 a 2:00 p. m.
        assertEquals(
            mapOf(jueves to listOf(FranjaHoraria.de(13, 0, 14, 0), FranjaHoraria.de(14, 0, 15, 0))),
            PreferenciasDiasBloqueados.rangosDeTexto("2099-10-08@13|14")
        )

        val dias = PreferenciasDiasBloqueados(context)
        dias.agregarRango(jueves, FranjaHoraria.de(15, 0, 16, 0))
        dias.agregarRango(jueves, FranjaHoraria.de(9, 0, 10, 30))
        assertEquals("2099-10-08@09:00-10:30|15:00-16:00", dias.horasComoTexto())
        assertTrue(dias.marcaCambio() > 1L)

        // Lo guardado sobrevive a abrir la app de nuevo.
        val otraVez = PreferenciasDiasBloqueados(context)
        assertEquals(2, otraVez.rangosCongelados()[jueves]?.size)
        otraVez.quitarRango(jueves, FranjaHoraria.de(9, 0, 10, 30))
        assertEquals(listOf(FranjaHoraria.de(15, 0, 16, 0)), otraVez.rangosCongelados()[jueves])
    }

    @Test
    fun minimo_de_clases_se_guarda_y_se_limpia() {
        val horario = PreferenciasHorario(context)
        assertEquals(2, horario.obtenerMinClasesPorReserva())
        horario.guardarMinClasesPorReserva(1)
        assertEquals(1, PreferenciasHorario(context).obtenerMinClasesPorReserva())
        // Un valor raro (de una copia corrupta) cae al predeterminado.
        horario.guardarMinClasesPorReserva(9)
        assertEquals(2, horario.obtenerMinClasesPorReserva())
    }

    @Test
    fun recien_instalada_no_tiene_marca() {
        assertEquals(0L, PreferenciasHorario(context).marcaCambio())
        assertEquals(0L, PreferenciasDiasBloqueados(context).marcaCambio())
    }

    @Test
    fun horario_guardado_por_una_version_anterior_cuenta_para_respaldarse() {
        // Versiones anteriores guardaban el horario sin marca de cambio.
        context.getSharedPreferences("preferencias_horario", Context.MODE_PRIVATE).edit()
            .putString("horario_semanal", HorarioSemanal.PREDETERMINADO.aTexto()).commit()
        assertEquals(1L, PreferenciasHorario(context).marcaCambio())
    }

    @Test
    fun cada_cambio_marca_la_hora_y_avisa() {
        val prefs = PreferenciasHorario(context)
        var avisos = 0
        prefs.alCambiar = { avisos++ }
        prefs.guardarDia(DayOfWeek.MONDAY, listOf(FranjaHoraria.de(8, 0, 12, 0)))
        prefs.guardarMargenMinutos(15)
        assertEquals(2, avisos)
        assertTrue(prefs.marcaCambio() > 1L)

        val dias = PreferenciasDiasBloqueados(context)
        var avisosDias = 0
        dias.alCambiar = { avisosDias++ }
        dias.bloquear(LocalDate.now().plusDays(3))
        assertEquals(1, avisosDias)
        assertTrue(dias.marcaCambio() > 1L)
    }

    @Test
    fun lo_que_baja_de_la_nube_se_aplica_sin_volver_a_subirse() {
        val prefs = PreferenciasHorario(context)
        var avisos = 0
        prefs.alCambiar = { avisos++ }
        val horario = HorarioSemanal(mapOf(DayOfWeek.FRIDAY to listOf(FranjaHoraria.de(9, 0, 11, 0))))
        prefs.aplicarDesdeNube(
            horario = horario, margen = 45, minutosPorClase = 90,
            modos = mapOf(TipoVehiculo.MOTO to ModoOferta.SIEMPRE), marca = 1_234L
        )
        assertEquals(0, avisos)
        assertEquals(1_234L, prefs.marcaCambio())
        // Y sigue ahí al volver a abrir la app.
        val reabierta = PreferenciasHorario(context)
        assertEquals(horario, reabierta.obtenerHorario())
        assertEquals(45, reabierta.obtenerMargenMinutos())
        assertEquals(90, reabierta.obtenerMinutosPorClase())
        assertEquals(ModoOferta.SIEMPRE, reabierta.obtenerModo(TipoVehiculo.MOTO))

        val manana = LocalDate.now().plusDays(1)
        val dias = PreferenciasDiasBloqueados(context)
        dias.alCambiar = { avisos++ }
        dias.aplicarDesdeNube("$manana,2000-01-01", 1_234L)
        assertEquals(0, avisos)
        // Las fechas que ya pasaron se descartan.
        assertEquals(setOf(manana), PreferenciasDiasBloqueados(context).bloqueados())
    }
}
