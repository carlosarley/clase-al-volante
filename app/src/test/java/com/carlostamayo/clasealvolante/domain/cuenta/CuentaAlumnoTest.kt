package com.carlostamayo.clasealvolante.domain.cuenta

import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CuentaAlumnoTest {

    private fun alumno(
        id: Long,
        valor: Long = 0,
        carro: Int = 0,
        moto: Int = 0,
        previasCarro: Int = 0,
        previasMoto: Int = 0
    ) = AlumnoEntity(
        id = id,
        nombre = "Alumno $id",
        telefono = "",
        direccion = "",
        profesion = "",
        valorPaquete = valor,
        clasesAsignadasCarro = carro,
        clasesAsignadasMoto = moto,
        clasesPreviasCarro = previasCarro,
        clasesPreviasMoto = previasMoto
    )

    @Test
    fun `el saldo es lo que falta y nunca es negativo`() {
        assertEquals(300_000L, SaldoDinero(1_000_000, 700_000).saldo)
        assertEquals(0L, SaldoDinero(1_000_000, 1_200_000).saldo)
        assertTrue(SaldoDinero(1_000_000, 1_000_000).pagadoCompleto)
    }

    @Test
    fun `sin paquete no se da por pagado ni hay fraccion`() {
        val sinPaquete = SaldoDinero(0, 50_000)
        assertFalse(sinPaquete.pagadoCompleto)
        assertEquals(0f, sinPaquete.fraccionPagada)
        assertTrue(sinPaquete.hayMovimiento)
        assertFalse(SaldoDinero(0, 0).hayMovimiento)
    }

    @Test
    fun `la fraccion pagada se acota entre 0 y 1`() {
        assertEquals(0.25f, SaldoDinero(400, 100).fraccionPagada)
        assertEquals(1f, SaldoDinero(400, 900).fraccionPagada)
    }

    @Test
    fun `deudores solo con paquete y saldo, de mayor a menor`() {
        val alumnos = listOf(
            alumno(1, valor = 1_000_000),
            alumno(2, valor = 500_000),
            alumno(3, valor = 800_000),
            alumno(4, valor = 0)
        )
        val pagado = mapOf(1L to 900_000L, 2L to 500_000L)

        val deudores = CuentaAlumno.deudores(alumnos, pagado)

        assertEquals(listOf(3L, 1L), deudores.map { it.alumno.id })
        assertEquals(listOf(800_000L, 100_000L), deudores.map { it.saldo })
        assertEquals(listOf(0L, 900_000L), deudores.map { it.pagado })
    }

    @Test
    fun `el progreso de clases cuenta restantes y fraccion`() {
        val p = ProgresoClases(asignadas = 20, tomadas = 12)
        assertEquals(8, p.restantes)
        assertEquals(0.6f, p.fraccion)
        assertFalse(p.completo)
        assertEquals(0, ProgresoClases(10, 14).restantes)
        assertTrue(ProgresoClases(0, 3).completo)
    }

    @Test
    fun `completa el paquete solo cuando cubre carro y moto`() {
        val a = alumno(1, carro = 20, moto = 10, previasCarro = 5)
        assertFalse(CuentaAlumno.completoSuPaquete(a, 15, 9))
        assertTrue(CuentaAlumno.completoSuPaquete(a, 15, 10))
        // Las previas cuentan.
        assertTrue(CuentaAlumno.completoSuPaquete(alumno(2, carro = 10, previasCarro = 10), 0, 0))
    }

    @Test
    fun `sin paquete asignado nunca se termina solo`() {
        assertFalse(CuentaAlumno.completoSuPaquete(alumno(1), 40, 40))
    }
}
