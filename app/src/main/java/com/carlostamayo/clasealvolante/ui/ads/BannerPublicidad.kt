package com.carlostamayo.clasealvolante.ui.ads

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/** ID del bloque "Banner inferior" (cuenta real de AdMob). */
private const val BANNER_AD_UNIT_ID = "ca-app-pub-3782143514944816/7115687198"

/**
 * Banner adaptativo anclado al fondo de la pantalla. Solo se pinta cuando el
 * usuario NO tiene licencia activa (lo decide [com.carlostamayo.clasealvolante.ui.paywall.LicenseGate]).
 * Incluye el acceso directo "Quitar publicidad" que lleva al paywall.
 */
@Composable
fun BannerPublicidad(onQuitarPublicidad: () -> Unit) {
    val context = LocalContext.current
    val anchoDp = LocalConfiguration.current.screenWidthDp

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onQuitarPublicidad) {
                Text(
                    "Quitar publicidad",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 0.dp),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(
                        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                            ctx, anchoDp
                        )
                    )
                    adUnitId = BANNER_AD_UNIT_ID
                    loadAd(AdRequest.Builder().build())
                }
            }
        )
    }
}
