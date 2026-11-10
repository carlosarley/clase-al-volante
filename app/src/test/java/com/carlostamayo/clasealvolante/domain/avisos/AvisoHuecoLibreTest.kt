package com.carlostamayo.clasealvolante.domain.avisos

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class AvisoHuecoLibreTest {

    private fun alumno(
        nombre: String,
        carro: String = "",
        moto: String = "",
        telefono: String = "3001234567",
        terminado: Boolean = false,
        tipo: TipoPersona = TipoPersona.ALUMNO
    ) = AlumnoEntity(
        nombre = nombre, telefono = telefono, direccion = "", profesion = "",
        categoriaCarro = carro, categoriaMoto = moto, terminado = terminado, tipo = tipo
    )

    private val alumnos = listOf(
        alumno("Zoe Carro", carro = "B1"),
        alumno("Ana Ambas", carro = "B1", moto = "A2"),
        alumno("Mario Moto", moto = "A2"),
        alumno("Sin Categoria"),
        alumno("Sin Telefono", carro = "B1", telefono = " "),
        alumno("Ya Termino", carro = "B1", terminado = true),
        alumno("Profe", carro = "B1", tipo = TipoPersona.PROFESOR)
    )

    @Test
    fun `carro les llega solo a los de carro activos con telefono`() {
        val nombres = AvisoHuecoLibre.destinatarios(alumnos, TipoVehiculo.CARRO).map { it.nombre }
        assertEquals(listOf("Ana Ambas", "Zoe Carro"), nombres)
    }

    @Test
    fun `moto les llega solo a los de moto`() {
        val nombres = AvisoHuecoLibre.destinatarios(alumnos, TipoVehiculo.MOTO).map { it.nombre }
        assertEquals(listOf("Ana Ambas", "Mario Moto"), nombres)
    }

    @Test
    fun `el mensaje lleva dia, horas, vehiculo y el nombre de pila`() {
        val hueco = HuecoLibre(TipoVehiculo.CARRO, DiaHueco.HOY, LocalTime.of(8, 30), LocalTime.of(11, 30))
        val base = AvisoHuecoLibre.textoBase(hueco) { "${it.hour}:${it.minute.toString().padStart(2, '0')}" }
        assertEquals(
            "Hola Ana 👋 Hoy me quedó libre de 8:30 a 11:30 para clase de carro 🚗. " +
                "Si quieres aprovecharlo, respóndeme y te la aparto.",
            AvisoHuecoLibre.paraAlumno(base, "Ana María Pérez")
        )
    }
}
