package com.carlostamayo.clasealvolante.data.preferencias

import android.content.Context
import android.content.SharedPreferences
import com.carlostamayo.clasealvolante.util.AccionesContacto
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Preferencia del instructor sobre con qué app abrir a los alumnos cuando tiene
 * más de una opción instalada:
 *  - WhatsApp normal vs. WhatsApp Business
 *  - Waze vs. Google Maps
 *
 * Cada preferencia guarda o bien [PREGUNTAR] (mostrar el diálogo cada vez) o el
 * nombre de paquete de la app elegida. Se persiste en SharedPreferences (valor
 * único por dispositivo) y se puede cambiar desde "Mi cuenta".
 */
class PreferenciasContacto(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _appWhatsApp = MutableStateFlow(prefs.getString(KEY_WHATSAPP, PREGUNTAR) ?: PREGUNTAR)
    val appWhatsApp: StateFlow<String> = _appWhatsApp

    private val _appMapas = MutableStateFlow(prefs.getString(KEY_MAPAS, PREGUNTAR) ?: PREGUNTAR)
    val appMapas: StateFlow<String> = _appMapas

    /**
     * Vuelve a leer lo guardado (después de bajar el respaldo de la nube). Si
     * la app elegida no está en este celular, [ContactoLauncher] pregunta.
     */
    fun recargar() {
        _appWhatsApp.value = prefs.getString(KEY_WHATSAPP, PREGUNTAR) ?: PREGUNTAR
        _appMapas.value = prefs.getString(KEY_MAPAS, PREGUNTAR) ?: PREGUNTAR
    }

    fun guardarAppWhatsApp(valor: String) {
        prefs.edit { putString(KEY_WHATSAPP, valor) }
        _appWhatsApp.value = valor
    }

    fun guardarAppMapas(valor: String) {
        prefs.edit { putString(KEY_MAPAS, valor) }
        _appMapas.value = valor
    }

    companion object {
        private const val ARCHIVO = "preferencias_contacto"
        private const val KEY_WHATSAPP = "app_whatsapp"
        private const val KEY_MAPAS = "app_mapas"

        /** Valor especial: preguntar cada vez en lugar de recordar una app. */
        const val PREGUNTAR = "PREGUNTAR"

        /** Etiqueta legible para cada paquete conocido. */
        fun etiqueta(paquete: String): String = when (paquete) {
            AccionesContacto.PAQUETE_WHATSAPP -> "WhatsApp"
            AccionesContacto.PAQUETE_WHATSAPP_BUSINESS -> "WhatsApp Business"
            AccionesContacto.PAQUETE_WAZE -> "Waze"
            AccionesContacto.PAQUETE_MAPS -> "Google Maps"
            else -> paquete
        }
    }
}
