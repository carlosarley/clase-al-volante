package com.carlostamayo.clasealvolante.data.repository

import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import org.junit.Assert.assertEquals
import org.junit.Test

class ReprogramarSesionTest {

    @Test
    fun reprogramar_una_cancelada_la_deja_programada() {
        assertEquals(EstadoSesion.PROGRAMADA, estadoAlGuardarCambios(EstadoSesion.CANCELADA))
    }

    @Test
    fun editar_una_programada_la_deja_programada() {
        assertEquals(EstadoSesion.PROGRAMADA, estadoAlGuardarCambios(EstadoSesion.PROGRAMADA))
    }

    @Test
    fun una_tomada_no_cambia_de_estado() {
        assertEquals(EstadoSesion.TOMADA, estadoAlGuardarCambios(EstadoSesion.TOMADA))
    }
}
