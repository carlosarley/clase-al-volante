package com.carlostamayo.clasealvolante.ui.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

private const val TAG = "InterstitialAds"

/** ID del bloque intersticial "Video entre pestañas" (cuenta real de AdMob). */
private const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3782143514944816/6172893772"

/**
 * Anuncios intersticiales de video (pantalla completa, ~5-10 s de video y
 * luego botón de cerrar). Solo se muestran a usuarios SIN licencia, al cambiar
 * entre pestañas principales, y nunca más seguido que [COOLDOWN_MS] — mostrar
 * intersticiales en cada toque viola las políticas de AdMob y espanta al
 * usuario.
 */
object InterstitialAds {

    /** Mínimo tiempo entre intersticiales (también aplica al primero tras abrir la app). */
    private const val COOLDOWN_MS = 3 * 60 * 1000L

    private var cargado: InterstitialAd? = null
    private var cargando = false

    /** Arranca "recién mostrado" para dar un periodo de gracia al abrir la app. */
    private var ultimaVezMostrado = System.currentTimeMillis()

    /** Precarga el próximo anuncio para que al mostrarse no haya espera. */
    fun precargar(context: Context) {
        if (cargado != null || cargando) return
        cargando = true
        InterstitialAd.load(
            context.applicationContext,
            INTERSTITIAL_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    cargado = ad
                    cargando = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "No se pudo cargar intersticial: ${error.message}")
                    cargado = null
                    cargando = false
                }
            }
        )
    }

    /**
     * Muestra el intersticial si hay uno cargado Y ya pasó el cooldown.
     * El caller es responsable de verificar que el usuario no tenga licencia.
     * Devuelve true si se mostró.
     */
    fun mostrarSiToca(activity: Activity): Boolean {
        val ahora = System.currentTimeMillis()
        if (ahora - ultimaVezMostrado < COOLDOWN_MS) return false
        val ad = cargado ?: run {
            // No hay anuncio listo: precargamos para la próxima oportunidad.
            precargar(activity)
            return false
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                precargar(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "No se pudo mostrar intersticial: ${error.message}")
                precargar(activity)
            }
        }
        cargado = null
        ultimaVezMostrado = ahora
        ad.show(activity)
        return true
    }
}
