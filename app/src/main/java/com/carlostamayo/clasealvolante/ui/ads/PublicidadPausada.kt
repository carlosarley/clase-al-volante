package com.carlostamayo.clasealvolante.ui.ads

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pausa temporal de la publicidad ganada al ver un anuncio recompensado:
 * [DURACION_MINUTOS] minutos sin banner ni intersticiales. Se persiste en
 * SharedPreferences (sobrevive reinicios) y se expone como StateFlow para que
 * la UI reaccione al instante cuando el usuario gana la recompensa.
 *
 * Es media hora a propósito: alcanza para salir del paso, pero la forma de
 * quitar la publicidad de verdad es un plan.
 *
 * Aparte del video está el regalo: la semana de bienvenida y los días ganados
 * por referidos ([aplicarRegalo]). La pausa vigente es la que dure más.
 */
object PublicidadPausada {

    const val DURACION_MINUTOS = 30

    private const val PREFS = "publicidad_pausada"
    private const val PREF_HASTA = "sin_publicidad_hasta"
    private const val PREF_REGALO = "regalo_hasta"
    private const val DURACION_MS = DURACION_MINUTOS * 60L * 1000

    private var videoHasta = 0L
    private var regaloHasta = 0L
    private val _hastaMillis = MutableStateFlow(0L)

    /** Instante (epoch millis) hasta el que la publicidad está pausada. */
    val hastaMillis: StateFlow<Long> = _hastaMillis.asStateFlow()

    /** Cargar el valor persistido. Llamar una vez desde Application.onCreate. */
    fun iniciar(context: Context) {
        videoHasta = prefs(context).getLong(PREF_HASTA, 0L)
        regaloHasta = prefs(context).getLong(PREF_REGALO, 0L)
        publicar()
    }

    /** Activa [DURACION_MINUTOS] minutos sin publicidad a partir de ahora (recompensa ganada). */
    fun activar(context: Context) {
        val hasta = System.currentTimeMillis() + DURACION_MS
        prefs(context).edit().putLong(PREF_HASTA, hasta).apply()
        videoHasta = hasta
        publicar()
    }

    /** Sin publicidad hasta [hasta] por bienvenida y referidos (lo calcula el ReferidoRepository). */
    fun aplicarRegalo(context: Context, hasta: Long) {
        prefs(context).edit().putLong(PREF_REGALO, hasta).apply()
        regaloHasta = hasta
        publicar()
    }

    private fun publicar() {
        _hastaMillis.value = maxOf(videoHasta, regaloHasta)
    }

    /** ¿La pausa sigue vigente en este momento? */
    fun vigente(): Boolean = _hastaMillis.value > System.currentTimeMillis()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
