package com.carlostamayo.clasealvolante.domain.avisos

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class GruposAlumnosTest {

    private val enlaces = EnlacesGrupos(
        carro = "https://chat.whatsapp.com/CARRO1",
        moto = "https://chat.whatsapp.com/MOTO1",
        general = "https://chat.whatsapp.com/GENERAL1"
    )

    private fun alumno(carro: String = "", moto: String = "") = AlumnoEntity(
        nombre = "Ana María", telefono = "3001234567", direccion = "", profesion = "",
        categoriaCarro = carro, categoriaMoto = moto
    )

    @Test
    fun `limpia los parametros de rastreo del enlace`() {
        assertEquals(
            "https://chat.whatsapp.com/HQGwZe1sCvD1OTmNMnIK4F",
            GruposAlumnos.limpiarEnlace(" https://chat.whatsapp.com/HQGwZe1sCvD1OTmNMnIK4F?s=cl&p=a&iam=2 ")
        )
        assertEquals("", GruposAlumnos.limpiarEnlace("  "))
        assertNull(GruposAlumnos.limpiarEnlace("https://evil.com/chat.whatsapp.com/x"))
        assertNull(GruposAlumnos.limpiarEnlace("https://chat.whatsapp.com/"))
    }

    @Test
    fun `cada alumno recibe solo los grupos de sus vehiculos mas el general`() {
        val soloCarro = GruposAlumnos.bloquePara(alumno(carro = "B1"), enlaces)
        assertTrue("CARRO1" in soloCarro)
        assertFalse("MOTO1" in soloCarro)
        assertTrue("GENERAL1" in soloCarro)

        val ambos = GruposAlumnos.bloquePara(alumno(carro = "B1", moto = "A2"), enlaces)
        assertTrue("CARRO1" in ambos && "MOTO1" in ambos && "GENERAL1" in ambos)

        val sinCategoria = GruposAlumnos.bloquePara(alumno(), enlaces)
        assertEquals("💬 Grupo general (tips, noticias y reels):\nhttps://chat.whatsapp.com/GENERAL1", sinCategoria)
    }

    @Test
    fun `sin enlaces no hay invitacion`() {
        assertEquals("", GruposAlumnos.invitacion(alumno(carro = "B1"), EnlacesGrupos()))
    }

    @Test
    fun `el mensaje para el grupo saluda a todos`() {
        val hueco = HuecoLibre(TipoVehiculo.MOTO, DiaHueco.MANANA, LocalTime.of(14, 0), LocalTime.of(16, 0))
        val base = AvisoHuecoLibre.textoBase(hueco) { "${it.hour}:00" }
        assertEquals(
            "Hola a todos 👋 Mañana me quedó libre de 14:00 a 16:00 para clase de moto 🏍. " +
                "Si quieres aprovecharlo, escríbeme al privado y te la aparto.",
            GruposAlumnos.paraGrupo(base)
        )
    }
}
