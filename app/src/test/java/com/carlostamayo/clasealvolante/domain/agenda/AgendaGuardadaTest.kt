package com.carlostamayo.clasealvolante.domain.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek

class AgendaGuardadaTest {

    private val horario = HorarioSemanal(
        mapOf(
            DayOfWeek.TUESDAY to listOf(FranjaHoraria.de(6, 0, 13, 0), FranjaHoraria.de(14, 30, 17, 30)),
            DayOfWeek.SATURDAY to listOf(FranjaHoraria.de(7, 0, 12, 0))
        )
    )

    private val agenda = AgendaGuardada(
        horario = horario.aTexto(),
        diasCongelados = "2026-10-23,2026-10-24",
        margenMinutos = 15,
        minutosPorClase = 60,
        modos = mapOf("CARRO" to "SIEMPRE", "MOTO" to "SOLO_DE_RESPALDO"),
        actualizadoEn = 1_790_000_000_000,
        pasoInicioMinutos = 60,
        porBloques = true
    )

    /** Firestore devuelve los números enteros como Long, no como Int. */
    private fun comoFirestore(mapa: Map<String, Any>): Map<String, Any> =
        mapa.mapValues { (_, v) -> if (v is Int) v.toLong() else v }

    @Test
    fun ida_y_vuelta_conserva_todo() {
        val leida = AgendaGuardada.deMapa(comoFirestore(agenda.aMapa()))
        assertEquals(agenda, leida)
        assertEquals(horario, HorarioSemanal.deTexto(leida!!.horario))
    }

    @Test
    fun sin_agenda_o_incompleta_no_se_aplica() {
        assertNull(AgendaGuardada.deMapa(null))
        assertNull(AgendaGuardada.deMapa(agenda.aMapa() - "horario"))
        assertNull(AgendaGuardada.deMapa(agenda.aMapa() - "actualizadoEn"))
        // Un horario vacío pisaría el del teléfono con cero disponibilidad.
        assertNull(AgendaGuardada.deMapa(agenda.aMapa() + ("horario" to "")))
    }

    @Test
    fun campos_opcionales_toman_valores_por_defecto() {
        val minima = mapOf("horario" to horario.aTexto(), "actualizadoEn" to 5L)
        val leida = AgendaGuardada.deMapa(minima)!!
        assertEquals("", leida.diasCongelados)
        assertEquals(HorarioSemanal.MINUTOS_POR_CLASE_PREDETERMINADO, leida.minutosPorClase)
        assertEquals(emptyMap<String, String>(), leida.modos)
        // Copias de antes de que existiera la opción: horas en punto y media.
        assertEquals(HorarioSemanal.PASO_INICIO_PREDETERMINADO, leida.pasoInicioMinutos)
        assertEquals(false, leida.porBloques)
    }

    @Test
    fun app_reinstalada_baja_lo_de_la_nube() {
        assertEquals(AccionAgenda.BAJAR, decidirAgenda(local = 0, remoto = 1_790_000_000_000))
    }

    @Test
    fun cambio_sin_red_se_sube() {
        assertEquals(AccionAgenda.SUBIR, decidirAgenda(local = 2_000, remoto = 1_000))
    }

    @Test
    fun nube_mas_nueva_gana() {
        assertEquals(AccionAgenda.BAJAR, decidirAgenda(local = 1_000, remoto = 2_000))
    }

    @Test
    fun iguales_no_hace_nada() {
        assertEquals(AccionAgenda.NADA, decidirAgenda(local = 1_000, remoto = 1_000))
    }

    @Test
    fun horario_de_antes_sin_respaldo_se_sube() {
        // Versiones anteriores no tenían marca: cuenta como 1 y la nube está vacía.
        assertEquals(AccionAgenda.SUBIR, decidirAgenda(local = 1, remoto = null))
    }

    @Test
    fun telefono_nuevo_sin_nada_no_sube_el_predeterminado() {
        assertEquals(AccionAgenda.NADA, decidirAgenda(local = 0, remoto = null))
    }
}
