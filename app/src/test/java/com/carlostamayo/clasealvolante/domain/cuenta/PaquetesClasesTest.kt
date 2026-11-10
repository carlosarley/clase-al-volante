package com.carlostamayo.clasealvolante.domain.cuenta

import org.junit.Assert.assertEquals
import org.junit.Test

class PaquetesClasesTest {

    @Test
    fun `limpiar ordena, quita repetidos y fuera de rango y deja maximo 5`() {
        assertEquals(
            listOf(4, 6, 8, 12, 20),
            PaquetesClases.limpiar(listOf(20, 6, 0, 12, 6, 101, 8, 4, 30))
        )
    }

    @Test
    fun `sin paquetes guardados se usan 6, 12 y 20`() {
        assertEquals(listOf(6, 12, 20), PaquetesClases.desdeFirestore(null))
        assertEquals(listOf(6, 12, 20), PaquetesClases.desdeFirestore(emptyList<Long>()))
    }

    @Test
    fun `lee los numeros de Firestore que llegan como Long`() {
        assertEquals(listOf(10, 15), PaquetesClases.desdeFirestore(listOf(15L, 10L)))
    }
}
