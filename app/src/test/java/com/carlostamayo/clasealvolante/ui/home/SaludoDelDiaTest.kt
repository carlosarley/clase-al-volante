package com.carlostamayo.clasealvolante.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class SaludoDelDiaTest {

    private val pico = setOf(6, 7, 8, 9, 0)

    @Test
    fun saludo_lleva_solo_el_primer_nombre() {
        assertEquals("Buenos días, Carlos", saludoConNombre("Buenos días", "  Carlos   Tamayo "))
        assertEquals("Buenos días", saludoConNombre("Buenos días", null))
        assertEquals("Buenos días", saludoConNombre("Buenos días", "   "))
    }

    @Test
    fun sin_pico_y_placa_puede_salir() {
        val m = mensajePicoYPlaca(null, null, emptyList(), sinVehiculos = false, totalVehiculos = 1, ciudad = "Bogotá")
        assertEquals(EstadoSalida.PUEDE_SALIR, m.estado)
        assertEquals("Hoy no hay pico y placa en Bogotá", m.titulo)
        assertEquals("Puedes sacar tu vehículo.", m.detalle)
    }

    @Test
    fun festivo_no_hay_pico_y_placa() {
        val m = mensajePicoYPlaca(pico, "Día de la Raza", emptyList(), sinVehiculos = false, totalVehiculos = 2)
        assertEquals(EstadoSalida.PUEDE_SALIR, m.estado)
        assertEquals("Es festivo (Día de la Raza). Puedes sacar todos tus vehículos.", m.detalle)
    }

    @Test
    fun con_pico_y_placa_y_vehiculo_libre() {
        val m = mensajePicoYPlaca(pico, null, emptyList(), sinVehiculos = false, totalVehiculos = 1)
        assertEquals(EstadoSalida.PUEDE_SALIR, m.estado)
        assertEquals("Placas terminadas en 6, 7, 8, 9 y 0. Tu vehículo puede salir.", m.detalle)
    }

    @Test
    fun con_pico_y_placa_y_vehiculo_restringido() {
        val m = mensajePicoYPlaca(pico, null, listOf("JKL480"), sinVehiculos = false, totalVehiculos = 1)
        assertEquals(EstadoSalida.NO_PUEDE_SALIR, m.estado)
        assertEquals("Tu vehículo JKL480 no puede salir.", m.detalle)
    }

    @Test
    fun solo_algunos_vehiculos_restringidos() {
        val m = mensajePicoYPlaca(pico, null, listOf("JKL480"), sinVehiculos = false, totalVehiculos = 2)
        assertEquals("No puede salir: JKL480. Los demás sí.", m.detalle)
    }

    @Test
    fun sin_vehiculos_invita_a_agregarlos() {
        val m = mensajePicoYPlaca(setOf(1), null, emptyList(), sinVehiculos = true, totalVehiculos = 0)
        assertEquals(EstadoSalida.SIN_VEHICULOS, m.estado)
        assertEquals("Placas terminadas en 1. Agrega tu carro o moto para saber si puede salir.", m.detalle)
    }
}
