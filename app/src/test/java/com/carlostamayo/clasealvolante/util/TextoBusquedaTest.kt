package com.carlostamayo.clasealvolante.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La búsqueda de alumnos debe encontrar "Muñoz" escribiendo "munoz" y "José"
 * escribiendo "jose". Si esto se rompe, el instructor cree que el alumno no
 * está registrado y lo crea repetido.
 */
class TextoBusquedaTest {

    @Test
    fun `quita tildes, dieresis y enie y pasa a minusculas`() {
        assertEquals("jose munoz", "José Muñoz".normalizarBusqueda())
        assertEquals("angel pena", "ÁNGEL PEÑA".normalizarBusqueda())
        assertEquals("guiro", "güiro".normalizarBusqueda())
    }

    @Test
    fun `colapsa espacios y recorta bordes`() {
        assertEquals("juan perez", "  Juan   Pérez ".normalizarBusqueda())
    }

    @Test
    fun `no toca numeros ni texto sin acentos`() {
        assertEquals("3001234567", "3001234567".normalizarBusqueda())
        assertEquals("b1", "B1".normalizarBusqueda())
    }

    @Test
    fun `encuentra el nombre sin importar la ortografia de la consulta`() {
        val q = "muñoz".normalizarBusqueda()
        assertTrue(coincideBusqueda(q, "Andrés Munoz"))
        assertTrue(coincideBusqueda("munoz".normalizarBusqueda(), "Andrés Muñoz"))
        assertTrue(coincideBusqueda("jose".normalizarBusqueda(), "José Alberto"))
    }

    @Test
    fun `busca en cualquiera de los campos`() {
        val q = "ingenieria".normalizarBusqueda()
        assertTrue(coincideBusqueda(q, "María Pérez", "300", "Ingeniería"))
        assertFalse(coincideBusqueda(q, "María Pérez", "300", "Abogada"))
    }
}
