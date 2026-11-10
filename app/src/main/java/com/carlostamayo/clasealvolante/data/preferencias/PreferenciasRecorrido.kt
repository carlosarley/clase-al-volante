package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Qué partes de la introducción ya vio el instructor: primero la bienvenida
 * (páginas deslizables), después el recorrido guiado sobre Inicio y, la
 * primera vez que se abre cada pestaña, su propio recorrido. "Cómo usar la
 * app" los reinicia todos para repetirlos.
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

    /** Pestañas (por ruta) cuyo recorrido propio ya se vio. */
    private val _pestanasVistas = MutableStateFlow(leerPestanas())
    val pestanasVistas: StateFlow<Set<String>> = _pestanasVistas

    fun marcarPestanaVista(ruta: String) {
        val nuevas = _pestanasVistas.value + ruta
        prefs.edit { putStringSet(KEY_PESTANAS, nuevas) }
        _pestanasVistas.value = nuevas
    }

    private fun leerPestanas(): Set<String> =
        prefs.getStringSet(KEY_PESTANAS, null)?.toSet().orEmpty()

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

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        _bienvenidaVista.value = prefs.getBoolean(KEY_BIENVENIDA, false)
        _visto.value = prefs.getBoolean(KEY_VISTO, false)
        _avisoVehiculoVisto.value = prefs.getBoolean(KEY_AVISO_VEHICULO, false)
        _pestanasVistas.value = leerPestanas()
    }

    fun repetir() {
        prefs.edit {
            putBoolean(KEY_BIENVENIDA, false)
            putBoolean(KEY_VISTO, false)
            remove(KEY_PESTANAS)
        }
        _bienvenidaVista.value = false
        _visto.value = false
        _pestanasVistas.value = emptySet()
    }

    private companion object {
        const val ARCHIVO = "preferencias_recorrido"
        const val KEY_BIENVENIDA = "bienvenida_vista"
        const val KEY_VISTO = "visto"
        const val KEY_AVISO_VEHICULO = "aviso_vehiculo_visto"
        const val KEY_PESTANAS = "pestanas_vistas"
    }
}
