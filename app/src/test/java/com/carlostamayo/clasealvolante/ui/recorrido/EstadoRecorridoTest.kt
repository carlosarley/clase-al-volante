package com.carlostamayo.clasealvolante.ui.recorrido

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EstadoRecorridoTest {

    private val pasos = listOf(
        PasoRecorrido("Uno", "a"),
        PasoRecorrido("Dos", "b", objetivo = "x"),
        PasoRecorrido("Tres", "c")
    )

    @Test
    fun avanza_hasta_el_final_y_avisa_una_vez() {
        var terminado = 0
        val estado = EstadoRecorrido(pasos) { terminado++ }

        assertFalse(estado.activo)
        estado.iniciar()
        assertEquals(0, estado.indice)
        estado.siguiente()
        estado.siguiente()
        assertEquals(2, estado.indice)
        estado.siguiente()

        assertNull(estado.indice)
        assertEquals(1, terminado)
        estado.siguiente()
        estado.terminar()
        assertEquals(1, terminado)
    }

    @Test
    fun atras_no_baja_de_cero() {
        val estado = EstadoRecorrido(pasos)
        estado.iniciar()
        estado.anterior()
        assertEquals(0, estado.indice)
        estado.siguiente()
        estado.anterior()
        assertEquals(0, estado.indice)
    }

    @Test
    fun saltar_termina_desde_cualquier_paso() {
        var terminado = false
        val estado = EstadoRecorrido(pasos) { terminado = true }
        estado.iniciar()
        estado.siguiente()
        estado.terminar()
        assertFalse(estado.activo)
        assertTrue(terminado)
    }

    @Test
    fun sin_pasos_no_arranca() {
        val estado = EstadoRecorrido(emptyList())
        estado.iniciar()
        assertFalse(estado.activo)
    }

    @Test
    fun cambia_al_recorrido_de_una_pestana_y_avisa_al_suyo() {
        var inicio = 0
        var pestana = 0
        val estado = EstadoRecorrido(pasos) { inicio++ }
        estado.iniciar(pasosRecorridoPagos) { pestana++ }
        assertEquals(pasosRecorridoPagos, estado.pasos)
        repeat(pasosRecorridoPagos.size) { estado.siguiente() }
        assertFalse(estado.activo)
        assertEquals(0, inicio)
        assertEquals(1, pestana)
    }

    @Test
    fun no_interrumpe_un_recorrido_en_curso() {
        val estado = EstadoRecorrido(pasos)
        estado.iniciar()
        estado.siguiente()
        estado.iniciar(pasosRecorridoCuenta) {}
        assertEquals(pasos, estado.pasos)
        assertEquals(1, estado.indice)
    }

    @Test
    fun cada_recorrido_de_pestana_presenta_con_mascota_y_senala_algo() {
        assertEquals(setOf("calendario", "alumnos", "pagos", "cuenta"), recorridosPorPestana.keys)
        recorridosPorPestana.forEach { (ruta, pasos) ->
            assertTrue(ruta, pasos.first().ilustracion != null)
            assertTrue(ruta, pasos.drop(1).all { it.objetivo != null })
        }
    }

    @Test
    fun cada_pestana_del_recorrido_tiene_objetivo() {
        val objetivos = pasosRecorridoInicio.mapNotNull { it.objetivo }
        listOf("calendario", "alumnos", "pagos", "cuenta").forEach { ruta ->
            assertTrue(ruta, ObjetivoRecorrido.pestana(ruta) in objetivos)
        }
    }
}
