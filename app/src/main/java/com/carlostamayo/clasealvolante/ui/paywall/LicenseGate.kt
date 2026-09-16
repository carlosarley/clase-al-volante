package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.ui.ads.BannerPublicidad
import com.carlostamayo.clasealvolante.ui.ads.PublicidadPausada

/**
 * La app siempre es usable: en vez de bloquear con paywall, muestra un banner
 * de publicidad (AdMob) anclado abajo cuando el usuario NO tiene licencia
 * activa. La licencia se obtiene con la suscripción (mensual/anual) o con el
 * pago único de 1 mes (prepago, no se renueva) — ver [PaywallScreen].
 *
 * Mientras Play responde ([LicenseState.Cargando]) o si no hay conexión con
 * Play ([LicenseState.ErrorConexion]) no se muestra publicidad, para no
 * castigar a un suscriptor que abre la app sin internet.
 */
@Composable
fun LicenseGate(
    container: AppContainer,
    onQuitarPublicidad: () -> Unit,
    contenido: @Composable () -> Unit
) {
    val estado by container.billingManager.estado.collectAsState()
    val pausadaHasta by PublicidadPausada.hastaMillis.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            contenido()
        }
        val pausada = pausadaHasta > System.currentTimeMillis()
        if (estado is LicenseState.Inactiva && !LicenciaVitalicia.tiene() && !pausada) {
            BannerPublicidad(onQuitarPublicidad = onQuitarPublicidad)
        }
    }
}
