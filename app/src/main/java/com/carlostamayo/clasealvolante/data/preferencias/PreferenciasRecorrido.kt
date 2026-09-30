package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Qué partes de la introducción ya vio el instructor: primero la bienvenida
 * (páginas deslizables) y después el recorrido guiado sobre Inicio. Mientras
 * una esté en `false` se muestra; "Cómo usar la app" pone las dos en `false`
 * para repetirlas.
 */
class PreferenciasRecorrido(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _bienvenidaVista = MutableStateFlow(prefs.getBoolean(KEY_BIENVENIDA, false))
    val bienvenidaVista: StateFlow<Boolean> = _bienvenidaVista

    private val _visto = MutableStateFlow(prefs.getBoolean(KEY_VISTO, false))
    val visto: StateFlow<Boolean> = _visto

    /**
     * Si ya se mostró (una sola vez) el aviso de agregar vehículo. Después,
     * el recordatorio queda en la franja de Pico y Placa de Inicio.
     */
    private val _avisoVehiculoVisto = MutableStateFlow(prefs.getBoolean(KEY_AVISO_VEHICULO, false))
    val avisoVehiculoVisto: StateFlow<Boolean> = _avisoVehiculoVisto

    fun marcarAvisoVehiculoVisto() {
        prefs.edit { putBoolean(KEY_AVISO_VEHICULO, true) }
        _avisoVehiculoVisto.value = true
    }

    fun marcarBienvenidaVista() {
        prefs.edit { putBoolean(KEY_BIENVENIDA, true) }
        _bienvenidaVista.value = true
    }

    fun marcarVisto() {
        prefs.edit { putBoolean(KEY_VISTO, true) }
        _visto.value = true
    }

    fun repetir() {
        prefs.edit {
            putBoolean(KEY_BIENVENIDA, false)
            putBoolean(KEY_VISTO, false)
        }
        _bienvenidaVista.value = false
        _visto.value = false
    }

    private companion object {
        const val ARCHIVO = "preferencias_recorrido"
        const val KEY_BIENVENIDA = "bienvenida_vista"
        const val KEY_VISTO = "visto"
        const val KEY_AVISO_VEHICULO = "aviso_vehiculo_visto"
    }
}
