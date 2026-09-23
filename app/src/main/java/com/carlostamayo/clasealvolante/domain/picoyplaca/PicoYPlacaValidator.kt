package com.carlostamayo.clasealvolante.domain.picoyplaca

import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import java.time.LocalDate

/**
 * Motor de validación de Pico y Placa.
 *
 * Esquema vigente (Bogotá, rotación actual):
 *   - Días pares del mes: restringidas placas terminadas en {1, 2, 3, 4, 5}.
 *   - Días impares del mes: restringidas placas terminadas en {6, 7, 8, 9, 0}.
 *
 * Aplica L–V; festivos y fines de semana quedan libres. Si el esquema rota
 * el próximo enero, edita los sets en `RestriccionRule` (no hace falta tocar
 * este motor).
 */
object PicoYPlacaValidator {

    /**
     * Reglas vigentes, indexadas por ciudad en mayúsculas. Arranca con el
     * esquema de Bogotá y la app la reemplaza al iniciar con lo que el
     * instructor tenga configurado (ver `PreferenciasPicoYPlaca`), para que el
     * esquema se pueda cambiar sin sacar versión nueva.
     */
    @Volatile
    private var reglas: Map<String, RestriccionRule> = mapOf(
        "BOGOTÁ" to RestriccionRule(ciudad = "Bogotá")
    )

    /**
     * Reemplaza las reglas vigentes. Una lista vacía deja el Pico y Placa
     * apagado: [validar] responde `SinRestriccion` para cualquier placa.
     */
    fun configurar(nuevas: List<RestriccionRule>) {
        reglas = nuevas.associateBy { it.ciudad.trim().uppercase() }
    }

    /**
     * Dígitos finales de placa con restricción ese día en esa ciudad, para
     * carros. Null si ese día no hay Pico y Placa (no hay regla para la
     * ciudad, fin de semana o festivo).
     */
    fun digitosRestringidos(fecha: LocalDate, ciudad: String): Set<Int>? {
        val regla = reglas[ciudad.trim().uppercase()] ?: return null
        if (!regla.aplicaEn(fecha) || FestivosColombia.esFestivo(fecha)) return null
        return regla.digitosRestringidos(fecha)
    }

    fun validar(
        placa: String,
        fecha: LocalDate,
        ciudad: String,
        tipo: TipoVehiculo
    ): ResultadoPicoYPlaca {
        val regla = reglas[ciudad.trim().uppercase()]
            ?: return ResultadoPicoYPlaca.SinRestriccion

        // Motos exentas si la ciudad no las restringe.
        if (tipo == TipoVehiculo.MOTO && !regla.aplicaAMotos) {
            return ResultadoPicoYPlaca.SinRestriccion
        }

        // Fin de semana / días no aplicables.
        if (!regla.aplicaEn(fecha)) {
            return ResultadoPicoYPlaca.SinRestriccion
        }

        // Festivos nacionales: no aplica Pico y Placa.
        if (FestivosColombia.esFestivo(fecha)) {
            return ResultadoPicoYPlaca.SinRestriccion
        }

        val ultimoDigito = placa.trim().lastOrNull { it.isDigit() }?.digitToInt()
            ?: return ResultadoPicoYPlaca.SinRestriccion

        val diaEsPar = fecha.dayOfMonth % 2 == 0
        val restringido = ultimoDigito in regla.digitosRestringidos(fecha)

        return if (restringido) {
            ResultadoPicoYPlaca.ConRestriccion(
                "Pico y Placa en ${regla.ciudad}: placa \"$placa\" (dígito $ultimoDigito) " +
                    "tiene restricción el $fecha (día ${if (diaEsPar) "par" else "impar"})."
            )
        } else {
            ResultadoPicoYPlaca.SinRestriccion
        }
    }
}
