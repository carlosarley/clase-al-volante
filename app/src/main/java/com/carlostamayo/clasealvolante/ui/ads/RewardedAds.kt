package com.carlostamayo.clasealvolante.ui.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import android.widget.Toast
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

private const val TAG = "RewardedAds"

/** ID del bloque recompensado (cuenta real de AdMob). */
private const val REWARDED_AD_UNIT_ID = "ca-app-pub-3782143514944816/5100998022"

/**
 * Anuncio recompensado: el usuario ve un video completo (~30 s, lo decide
 * AdMob) y a cambio gana 30 minutos sin publicidad (ver [PublicidadPausada]).
 * A diferencia del intersticial, este SIEMPRE es voluntario: solo se muestra
 * cuando el usuario toca el botón en el paywall.
 */
object RewardedAds {

    private var cargado: RewardedAd? = null
    private var cargando = false

    fun precargar(context: Context) {
        if (cargado != null || cargando) return
        cargando = true
        RewardedAd.load(
            context.applicationContext,
            REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    cargado = ad
                    cargando = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "No se pudo cargar recompensado: ${error.message}")
                    cargado = null
                    cargando = false
                }
            }
        )
    }

    /**
     * Muestra el video. Si el usuario lo completa, activa los 30 minutos sin
     * publicidad. Si aún no hay anuncio cargado, avisa y precarga.
     */
    fun mostrar(activity: Activity) {
        val ad = cargado ?: run {
            Toast.makeText(
                activity,
                "El video aún se está cargando, intenta en unos segundos.",
                Toast.LENGTH_SHORT
            ).show()
            precargar(activity)
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                precargar(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "No se pudo mostrar recompensado: ${error.message}")
                precargar(activity)
            }
        }
        cargado = null
        ad.show(activity) {
            PublicidadPausada.activar(activity)
            Toast.makeText(
                activity,
                "¡Listo! ${PublicidadPausada.DURACION_MINUTOS} minutos sin publicidad 🎉",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
