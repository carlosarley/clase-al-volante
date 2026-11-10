package com.carlostamayo.clasealvolante.domain.cuenta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferidosTest {

    private val dia = 24L * 60 * 60 * 1000

    @Test
    fun base_es_el_primer_nombre_sin_tildes() {
        assertEquals("CARLOS", Referidos.base("Carlos Tamayo", "x@gmail.com"))
        assertEquals("NUNEZ", Referidos.base("  Núñez ", null))
    }

    @Test
    fun base_sin_nombre_usa_el_correo_y_se_recorta() {
        assertEquals("CARLOSARLEY0", Referidos.base(null, "carlos.arley0829@gmail.com"))
        assertEquals("VOLANTE", Referidos.base("", ""))
    }

    @Test
    fun candidatos_numeran_cuando_el_nombre_ya_existe() {
        assertEquals(listOf("ANA", "ANA2", "ANA3"), Referidos.candidatos("ANA").take(3).toList())
        // Muy corto para ser código solo: arranca numerado.
        assertEquals("AL2", Referidos.candidatos("AL").first())
    }

    @Test
    fun lee_el_codigo_del_enlace_de_play() {
        assertEquals("CARLOS", Referidos.desdeInstallReferrer("ref=carlos"))
        assertEquals("ANA2", Referidos.desdeInstallReferrer("utm_source=google&ref=ANA2"))
        assertNull(Referidos.desdeInstallReferrer("utm_source=google-play&utm_medium=organic"))
        assertNull(Referidos.desdeInstallReferrer(null))
    }

    @Test
    fun cuenta_nueva_tiene_una_semana() {
        assertEquals(7 * dia, Referidos.sinPublicidadHasta(0L, emptyList()))
    }

    @Test
    fun cada_referido_suma_cuatro_dias_encadenados() {
        // Dos referidos el día 1 de la semana de bienvenida: 7 + 4 + 4.
        assertEquals(15 * dia, Referidos.sinPublicidadHasta(0L, listOf(dia, dia)))
        // Uno que llega cuando ya se acabó todo cuenta desde su llegada.
        assertEquals(34 * dia, Referidos.sinPublicidadHasta(0L, listOf(30 * dia)))
    }

    @Test
    fun el_saldo_no_pasa_de_sesenta_dias() {
        // 20 referidos el mismo día: 7 + 80 días se quedan en 60.
        assertEquals(61 * dia, Referidos.sinPublicidadHasta(0L, List(20) { dia }))
        // Gastados 10 días del tope, el siguiente vuelve a sumar 4.
        assertEquals(65 * dia, Referidos.sinPublicidadHasta(0L, List(20) { dia } + 11 * dia))
        assertTrue(Referidos.enElTope(61 * dia, dia))
        assertFalse(Referidos.enElTope(7 * dia, 0L))
    }

    @Test
    fun solo_cuentas_recientes_pueden_usar_codigo() {
        assertTrue(Referidos.puedeUsarCodigo(0L, 6 * dia))
        assertFalse(Referidos.puedeUsarCodigo(0L, 8 * dia))
        assertFalse(Referidos.puedeUsarCodigo(null, 0L))
    }

    @Test
    fun id_referido_ignora_mayusculas_del_correo() {
        val id = Referidos.idReferido("Ana@Gmail.com")
        assertEquals(id, Referidos.idReferido("ana@gmail.com"))
        assertEquals(64, id.length)
        assertEquals(id.uppercase(), id)
    }
}
