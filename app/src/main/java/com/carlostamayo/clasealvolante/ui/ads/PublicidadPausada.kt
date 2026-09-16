package com.carlostamayo.clasealvolante.ui.ads

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pausa temporal de la publicidad ganada al ver un anuncio recompensado:
 * 24 horas sin banner ni intersticiales. Se persiste en SharedPreferences
 * (sobrevive reinicios) y se expone como StateFlow para que la UI reaccione
 * al instante cuando el usuario gana la recompensa.
 */
object PublicidadPausada {

    private const val PREFS = "publicidad_pausada"
    private const val PREF_HASTA = "sin_publicidad_hasta"
    private const val VEINTICUATRO_HORAS_MS = 24L * 60 * 60 * 1000

    private val _hastaMillis = MutableStateFlow(0L)

    /** Instante (epoch millis) hasta el que la publicidad está pausada. */
    val hastaMillis: StateFlow<Long> = _hastaMillis.asStateFlow()

    /** Cargar el valor persistido. Llamar una vez desde Application.onCreate. */
    fun iniciar(context: Context) {
        _hastaMillis.value = prefs(context).getLong(PREF_HASTA, 0L)
    }

    /** Activa 24 horas sin publicidad a partir de ahora (recompensa ganada). */
    fun activar24h(context: Context) {
        val hasta = System.currentTimeMillis() + VEINTICUATRO_HORAS_MS
        prefs(context).edit().putLong(PREF_HASTA, hasta).apply()
        _hastaMillis.value = hasta
    }

    /** ¿La pausa sigue vigente en este momento? */
    fun vigente(): Boolean = _hastaMillis.value > System.currentTimeMillis()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
