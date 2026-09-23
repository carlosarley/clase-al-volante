package com.carlostamayo.clasealvolante.domain.picoyplaca

import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Pruebas del motor de Pico y Placa de Bogotá.
 *
 * Esquema vigente: los días PARES del mes restringen las placas terminadas en
 * 1-5, y los IMPARES las terminadas en 6-9 y 0. Aplica de lunes a viernes,
 * salvo festivos, y las motos están exentas.
 *
 * Si el esquema rota en enero, estas pruebas son las que avisan que hay que
 * actualizar `RestriccionRule`.
 */
class PicoYPlacaValidatorTest {

    // Jueves 17 de septiembre de 2026: hábil, no festivo, día IMPAR.
    private val diaImpar = LocalDate.of(2026, 9, 17)

    // Viernes 18 de septiembre de 2026: hábil, no festivo, día PAR.
    private val diaPar = LocalDate.of(2026, 9, 18)

    @Test
    fun `dia impar restringe las placas terminadas en 6 7 8 9 y 0`() {
        listOf("ABC106", "ABC107", "ABC108", "ABC109", "ABC100").forEach { placa ->
            assertTrue(
                "$placa debería estar restringida el día impar",
                validar(placa, diaImpar) is ResultadoPicoYPlaca.ConRestriccion
            )
        }
    }

    @Test
    fun `dia impar deja circular las placas terminadas en 1 a 5`() {
        listOf("ABC101", "ABC102", "ABC103", "ABC104", "ABC105").forEach { placa ->
            assertTrue(
                "$placa debería poder circular el día impar",
                validar(placa, diaImpar) is ResultadoPicoYPlaca.SinRestriccion
            )
        }
    }

    @Test
    fun `dia par restringe las placas terminadas en 1 a 5`() {
        listOf("ABC101", "ABC102", "ABC103", "ABC104", "ABC105").forEach { placa ->
            assertTrue(
                "$placa debería estar restringida el día par",
                validar(placa, diaPar) is ResultadoPicoYPlaca.ConRestriccion
            )
        }
    }

    @Test
    fun `dia par deja circular las placas terminadas en 6 7 8 9 y 0`() {
        listOf("ABC106", "ABC107", "ABC108", "ABC109", "ABC100").forEach { placa ->
            assertTrue(
                "$placa debería poder circular el día par",
                validar(placa, diaPar) is ResultadoPicoYPlaca.SinRestriccion
            )
        }
    }

    @Test
    fun `el fin de semana no aplica`() {
        // Sábado 19 y domingo 20 de septiembre de 2026.
        listOf(LocalDate.of(2026, 9, 19), LocalDate.of(2026, 9, 20)).forEach { fecha ->
            assertTrue(
                "el ${fecha.dayOfWeek} no debería tener restricción",
                validar("ABC106", fecha) is ResultadoPicoYPlaca.SinRestriccion
            )
        }
    }

    @Test
    fun `los festivos no aplican`() {
        // 25 de diciembre de 2026 cae viernes (hábil) y es día impar, así que
        // sin la regla de festivos una placa en 6 quedaría restringida.
        val navidad = LocalDate.of(2026, 12, 25)

        assertTrue(
            validar("ABC106", navidad) is ResultadoPicoYPlaca.SinRestriccion
        )
    }

    @Test
    fun `las motos estan exentas en Bogota`() {
        assertTrue(
            PicoYPlacaValidator.validar(
                "MOT106", diaImpar, "Bogotá", TipoVehiculo.MOTO
            ) is ResultadoPicoYPlaca.SinRestriccion
        )
    }

    @Test
    fun `una ciudad sin regla configurada no restringe`() {
        assertTrue(
            PicoYPlacaValidator.validar(
                "ABC106", diaImpar, "Medellín", TipoVehiculo.CARRO
            ) is ResultadoPicoYPlaca.SinRestriccion
        )
    }

    @Test
    fun `el nombre de la ciudad no distingue mayusculas ni espacios`() {
        listOf("bogotá", "  BOGOTÁ  ", "Bogotá").forEach { ciudad ->
            assertTrue(
                "\"$ciudad\" debería resolver a la regla de Bogotá",
                PicoYPlacaValidator.validar(
                    "ABC106", diaImpar, ciudad, TipoVehiculo.CARRO
                ) is ResultadoPicoYPlaca.ConRestriccion
            )
        }
    }

    @Test
    fun `una placa sin digitos no se puede evaluar y se deja pasar`() {
        assertTrue(
            validar("ABCDEF", diaImpar) is ResultadoPicoYPlaca.SinRestriccion
        )
    }

    private fun validar(placa: String, fecha: LocalDate) =
        PicoYPlacaValidator.validar(placa, fecha, "Bogotá", TipoVehiculo.CARRO)

    @Test
    fun `los digitos del dia salen de la misma regla que valida`() {
        assertEquals(setOf(6, 7, 8, 9, 0), PicoYPlacaValidator.digitosRestringidos(diaImpar, "Bogotá"))
        assertEquals(setOf(1, 2, 3, 4, 5), PicoYPlacaValidator.digitosRestringidos(diaPar, "bogotá "))
        // Sábado: no hay Pico y Placa.
        assertNull(PicoYPlacaValidator.digitosRestringidos(LocalDate.of(2026, 9, 19), "Bogotá"))
        // Ciudad sin regla configurada.
        assertNull(PicoYPlacaValidator.digitosRestringidos(diaImpar, "Pasto"))
    }
}
