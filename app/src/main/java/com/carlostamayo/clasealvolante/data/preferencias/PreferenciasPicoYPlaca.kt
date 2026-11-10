package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
import com.carlostamayo.clasealvolante.domain.picoyplaca.RestriccionRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek

/**
 * La regla de Pico y Placa que usa este instructor.
 *
 * Antes estaba quemada en el código con el esquema de Bogotá, lo que obligaba
 * a sacar versión nueva cada enero (cuando rota) y dejaba por fuera a los
 * instructores de otras ciudades. Ahora es un dato editable desde "Mi cuenta".
 *
 * Se guarda en SharedPreferences y se empuja al [PicoYPlacaValidator] al
 * arrancar la app, para que todo el que ya lo usa (Home, Calendario, el
 * cálculo de disponibilidad) siga llamándolo igual.
 */
class PreferenciasPicoYPlaca(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _regla = MutableStateFlow(leer())
    val regla: StateFlow<RestriccionRule> = _regla

    private val _activo = MutableStateFlow(prefs.getBoolean(KEY_ACTIVO, true))
    /** Si el instructor no tiene Pico y Placa en su ciudad, lo apaga y listo. */
    val activo: StateFlow<Boolean> = _activo

    fun obtenerRegla(): RestriccionRule = _regla.value
    fun estaActivo(): Boolean = _activo.value

    /** Nombre de ciudad con el que se consulta el validador. */
    fun ciudad(): String = _regla.value.ciudad

    fun guardar(regla: RestriccionRule) {
        prefs.edit()
            .putString(KEY_CIUDAD, regla.ciudad)
            .putString(KEY_PARES, regla.digitosRestringidosDiasPares.joinToString(","))
            .putString(KEY_IMPARES, regla.digitosRestringidosDiasImpares.joinToString(","))
            .putString(KEY_DIAS, regla.diasAplicables.joinToString(",") { it.name })
            .putBoolean(KEY_MOTOS, regla.aplicaAMotos)
            .apply()
        _regla.value = regla
        aplicar()
    }

    fun guardarActivo(activo: Boolean) {
        prefs.edit().putBoolean(KEY_ACTIVO, activo).apply()
        _activo.value = activo
        aplicar()
    }

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        _regla.value = leer()
        _activo.value = prefs.getBoolean(KEY_ACTIVO, true)
        aplicar()
    }

    /**
     * Instala la regla en el validador. Se llama al arrancar la app y después
     * de cada cambio; si el Pico y Placa está apagado se instala un mapa vacío
     * y el validador responde "sin restricción" a todo.
     */
    fun aplicar() {
        PicoYPlacaValidator.configurar(
            if (_activo.value) listOf(_regla.value) else emptyList()
        )
    }

    private fun leer(): RestriccionRule {
        val base = RestriccionRule(ciudad = CIUDAD_POR_DEFECTO)
        return RestriccionRule(
            ciudad = prefs.getString(KEY_CIUDAD, null)?.takeIf { it.isNotBlank() }
                ?: base.ciudad,
            diasAplicables = prefs.getString(KEY_DIAS, null)
                ?.split(",")
                ?.mapNotNull { runCatching { DayOfWeek.valueOf(it.trim()) }.getOrNull() }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: base.diasAplicables,
            aplicaAMotos = prefs.getBoolean(KEY_MOTOS, base.aplicaAMotos),
            digitosRestringidosDiasPares = leerDigitos(KEY_PARES)
                ?: base.digitosRestringidosDiasPares,
            digitosRestringidosDiasImpares = leerDigitos(KEY_IMPARES)
                ?: base.digitosRestringidosDiasImpares
        )
    }

    /**
     * Lee un set de dígitos guardado como "1,2,3". Devuelve null si nunca se
     * guardó, pero un set VACÍO si el instructor lo dejó vacío a propósito
     * (significa "ningún dígito restringido ese tipo de día").
     */
    private fun leerDigitos(clave: String): Set<Int>? {
        val texto = prefs.getString(clave, null) ?: return null
        if (texto.isBlank()) return emptySet()
        return texto.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..9 }
            .toSet()
    }

    companion object {
        private const val ARCHIVO = "preferencias_pico_y_placa"
        private const val KEY_CIUDAD = "ciudad"
        private const val KEY_PARES = "digitos_pares"
        private const val KEY_IMPARES = "digitos_impares"
        private const val KEY_DIAS = "dias_aplicables"
        private const val KEY_MOTOS = "aplica_a_motos"
        private const val KEY_ACTIVO = "activo"

        const val CIUDAD_POR_DEFECTO = "Bogotá"
    }
}
