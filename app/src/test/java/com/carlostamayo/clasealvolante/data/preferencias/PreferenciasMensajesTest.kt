package com.carlostamayo.clasealvolante.data.preferencias

import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes.Companion.textoResena
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenciasMensajesTest {

    private val plantilla = "Hola {alumno} 👋 ¿Me dejas una reseña?\n{enlace_resena}\n\n{redes}\n\n¡Suerte!"

    @Test
    fun conEnlaceYRedes_salenAmbos() {
        val texto = textoResena(
            plantilla, "Juan Pérez", "https://g.page/r/x/review",
            "Instagram: https://instagram.com/yo\nTikTok: https://tiktok.com/@yo"
        )
        assertEquals(
            "Hola Juan 👋 ¿Me dejas una reseña?\nhttps://g.page/r/x/review\n\n" +
                "También me puedes seguir en:\nInstagram: https://instagram.com/yo\n" +
                "TikTok: https://tiktok.com/@yo\n\n¡Suerte!",
            texto
        )
    }

    @Test
    fun sinEnlaceNiRedes_noQuedanHuecos() {
        val texto = textoResena(plantilla, "Juan", "", "")
        assertEquals("Hola Juan 👋 ¿Me dejas una reseña?\n\n¡Suerte!", texto)
    }

    @Test
    fun sinRedes_noSaleElTituloDeRedes() {
        val texto = textoResena(plantilla, "Juan", "https://g.page/r/x/review", "  ")
        assertTrue(texto.contains("https://g.page/r/x/review"))
        assertFalse(texto.contains("seguir en"))
    }

    @Test
    fun porDefecto_esGenericoYSinEnlacesPropios() {
        val texto = textoResena(PreferenciasMensajes.RESENA_POR_DEFECTO, "Ana", "", "")
        assertFalse(texto.contains("http"))
        assertFalse(texto.contains("{"))
        assertTrue(texto.startsWith("Hola Ana 👋"))
    }
}
