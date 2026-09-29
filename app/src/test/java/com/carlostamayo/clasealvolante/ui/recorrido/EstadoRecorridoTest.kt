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
    fun cada_pestana_del_recorrido_tiene_objetivo() {
        val objetivos = pasosRecorridoInicio.mapNotNull { it.objetivo }
        listOf("calendario", "alumnos", "vehiculos", "pagos").forEach { ruta ->
            assertTrue(ruta, ObjetivoRecorrido.pestana(ruta) in objetivos)
        }
    }
}
