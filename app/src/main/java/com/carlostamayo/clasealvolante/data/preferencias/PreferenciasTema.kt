package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Modo claro u oscuro elegido con el botón de Inicio. Mientras el instructor
 * no lo toque, [oscuro] es null y la app sigue el modo del celular.
 */
class PreferenciasTema(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _oscuro = MutableStateFlow(
        if (prefs.contains(KEY_OSCURO)) prefs.getBoolean(KEY_OSCURO, false) else null
    )
    val oscuro: StateFlow<Boolean?> = _oscuro

    /** Vuelve a leer lo guardado (después de bajar el respaldo de la nube). */
    fun recargar() {
        _oscuro.value = if (prefs.contains(KEY_OSCURO)) prefs.getBoolean(KEY_OSCURO, false) else null
    }

    fun elegir(oscuro: Boolean) {
        prefs.edit { putBoolean(KEY_OSCURO, oscuro) }
        _oscuro.value = oscuro
    }

    private companion object {
        const val ARCHIVO = "preferencias_tema"
        const val KEY_OSCURO = "oscuro"
    }
}
