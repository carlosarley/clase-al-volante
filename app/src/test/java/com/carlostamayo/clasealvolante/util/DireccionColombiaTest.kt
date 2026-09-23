package com.carlostamayo.clasealvolante.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * El instructor navega con Waze a la dirección que escribió el alumno. Si la
 * dirección no queda en el formato canónico y con ciudad, el mapa lo manda a
 * otra parte (o no encuentra nada) y la clase se pierde.
 */
class DireccionColombiaTest {

    @Test
    fun `completa el tipo de via abreviado`() {
        assertEquals("Carrera 45 #23-12", DireccionColombia.normalizar("Cra 45 #23-12"))
        assertEquals("Carrera 45 #23-12", DireccionColombia.normalizar("kr 45 #23-12"))
        assertEquals("Calle 45 #23-12", DireccionColombia.normalizar("Cll 45 #23-12"))
        assertEquals("Diagonal 45 #23-12", DireccionColombia.normalizar("dg 45 #23-12"))
        assertEquals("Transversal 45 #23-12", DireccionColombia.normalizar("tv 45 #23-12"))
    }

    @Test
    fun `separa el tipo de via pegado al numero`() {
        assertEquals("Carrera 45 #23-12", DireccionColombia.normalizar("cra45#23-12"))
        assertEquals("Calle 7 #120-30", DireccionColombia.normalizar("calle7#120-30"))
    }

    @Test
    fun `unifica el marcador de numero`() {
        assertEquals("Calle 45 #23-12", DireccionColombia.normalizar("Calle 45 No 23-12"))
        assertEquals("Calle 45 #23-12", DireccionColombia.normalizar("Calle 45 No. 23 - 12"))
        assertEquals("Calle 45 #23-12", DireccionColombia.normalizar("Calle 45 Nro 23-12"))
        assertEquals("Calle 45 #23-12", DireccionColombia.normalizar("Calle 45 número 23-12"))
        assertEquals("Calle 45 #23-12", DireccionColombia.normalizar("CALLE 45 N° 23-12"))
    }

    @Test
    fun `pega la letra de nomenclatura en mayuscula`() {
        assertEquals("Calle 45A #23-12", DireccionColombia.normalizar("Calle 45 a #23-12"))
        assertEquals("Calle 45A #23B-12", DireccionColombia.normalizar("calle 45a # 23 b - 12"))
        assertEquals("Carrera 7A Sur #23-12", DireccionColombia.normalizar("cra 7a sur #23-12"))
    }

    @Test
    fun `respeta el barrio y lo escribe con mayuscula inicial`() {
        assertEquals(
            "Calle 45 #23-12, Barrio Laureles",
            DireccionColombia.normalizar("calle 45 #23-12, barrio laureles")
        )
        assertEquals(
            "Calle 45 #23-12, Barrio la Paz",
            DireccionColombia.normalizar("CALLE 45 #23-12, BARRIO LA PAZ")
        )
    }

    @Test
    fun `es idempotente`() {
        val estandar = DireccionColombia.normalizar("cra 45 no 23 - 12, apto 501")
        assertEquals("Carrera 45 #23-12, Apto 501", estandar)
        assertEquals(estandar, DireccionColombia.normalizar(estandar))
    }

    @Test
    fun `la direccion vacia se queda vacia`() {
        assertEquals("", DireccionColombia.normalizar(""))
        assertEquals("", DireccionColombia.normalizar("   "))
        assertEquals("", DireccionColombia.paraNavegacion("  ", "Bogotá"))
    }

    @Test
    fun `la navegacion agrega ciudad y pais`() {
        assertEquals(
            "Carrera 45 #23-12, Bogotá, Colombia",
            DireccionColombia.paraNavegacion("cra 45 #23-12", "Bogotá")
        )
    }

    @Test
    fun `la navegacion no repite la ciudad que ya venia escrita`() {
        assertEquals(
            "Calle 45 #23-12, Bogota, Colombia",
            DireccionColombia.paraNavegacion("Calle 45 #23-12, bogota", "Bogotá")
        )
    }

    @Test
    fun `la navegacion quita el detalle interno que confunde al mapa`() {
        assertEquals(
            "Carrera 7 #120-30, Medellín, Colombia",
            DireccionColombia.paraNavegacion("Cra 7 #120-30, Apto 501, Torre 2", "Medellín")
        )
        assertEquals(
            "Calle 45 #23-12, Cali, Colombia",
            DireccionColombia.paraNavegacion("Calle 45 #23-12 Apto 302", "Cali")
        )
    }

    @Test
    fun `la pista avisa solo cuando falta el numero`() {
        assertNull(DireccionColombia.pista("Calle 45 #23-12"))
        assertNull(DireccionColombia.pista(""))
        assertNotNull(DireccionColombia.pista("por la iglesia del barrio"))
        assertNotNull(DireccionColombia.pista("Calle 45 23 12"))
    }
}
