package com.carlostamayo.clasealvolante.ui.paywall

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.android.billingclient.api.ProductDetails
import com.carlostamayo.clasealvolante.data.auth.AuthRepository
import com.carlostamayo.clasealvolante.data.billing.BillingIds
import com.carlostamayo.clasealvolante.data.billing.BillingManager
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.ui.ads.RewardedAds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cuánto esperar a Play antes de explicar por qué no salen los planes. */
private const val ESPERA_PLANES_MS = 8_000L

/**
 * Pantalla para quitar la publicidad. Aquí vive la conexión con Google Play
 * y AdMob; lo que se ve está en [PaywallContenido].
 */
@Composable
fun PaywallScreen(
    billing: BillingManager,
    auth: AuthRepository,
    estado: LicenseState,
    onVolver: (() -> Unit)? = null
) {
    val producto by billing.detallesProducto.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Video recompensado listo para cuando lo pidan.
    LaunchedEffect(Unit) { RewardedAds.precargar(context) }

    // Si Play no manda los planes en unos segundos, se explica por qué en vez
    // de dejar el círculo girando para siempre.
    var intento by remember { mutableIntStateOf(0) }
    var cargaFallida by remember { mutableStateOf(false) }
    LaunchedEffect(producto, intento) {
        cargaFallida = false
        if (producto == null) {
            delay(ESPERA_PLANES_MS)
            cargaFallida = true
        }
    }

    PaywallContenido(
        planes = producto?.let(::planesDe),
        error = (estado as? LicenseState.ErrorConexion)?.mensaje,
        cargaFallida = cargaFallida,
        onComprar = { plan -> (context as? Activity)?.let { billing.comprar(it, plan) } },
        onReintentar = {
            intento++
            scope.launch {
                billing.recargarProductos()
                billing.refrescarEstado()
            }
        },
        onVerVideo = { (context as? Activity)?.let { RewardedAds.mostrar(it) } },
        onRestaurar = { scope.launch { billing.refrescarEstado() } },
        onVolver = onVolver,
        onCerrarSesion = { scope.launch { auth.logout() } }
    )
}

/** Un plan listo para mostrar, ya con el precio en la moneda local de Play. */
internal data class PlanVista(
    val plan: LicenseState.Plan,
    val titulo: String,
    val precio: String,
    val periodo: String,
    val destacado: Boolean,
    val etiqueta: String?,
    val prueba: String?,
    val textoBoton: String
)

/** Los planes de la suscripción, en el orden en que se muestran: anual primero. */
internal fun planesDe(producto: ProductDetails): List<PlanVista> {
    val ofertas = producto.subscriptionOfferDetails.orEmpty()
    fun oferta(id: String) = ofertas.firstOrNull { it.basePlanId == id }
    return listOfNotNull(
        oferta(BillingIds.PLAN_ANUAL)?.let {
            PlanVista(
                LicenseState.Plan.ANUAL, "Anual", precioDe(it), "al año",
                destacado = true, etiqueta = "Mejor precio", prueba = pruebaDe(it),
                textoBoton = "Suscribirme al plan anual"
            )
        },
        oferta(BillingIds.PLAN_MENSUAL)?.let {
            PlanVista(
                LicenseState.Plan.MENSUAL, "Mensual", precioDe(it), "al mes",
                destacado = false, etiqueta = null, prueba = pruebaDe(it),
                textoBoton = "Suscribirme al plan mensual"
            )
        },
        oferta(BillingIds.PLAN_UNICO)?.let {
            PlanVista(
                LicenseState.Plan.UNICO, "Un solo mes", precioDe(it), "pago único",
                destacado = false, etiqueta = "Sin renovación", prueba = null,
                textoBoton = "Pagar 1 mes"
            )
        }
    )
}

/**
 * Toma la primera fase de cobro real (no la fase trial $0). Si solo hay trial,
 * cae al primero. Play devuelve el precio ya formateado en moneda local.
 */
private fun precioDe(oferta: ProductDetails.SubscriptionOfferDetails): String {
    val fases = oferta.pricingPhases.pricingPhaseList
    val cobro = fases.firstOrNull { it.priceAmountMicros > 0 } ?: fases.firstOrNull()
    return cobro?.formattedPrice ?: "—"
}

/** Si la primera fase es $0 la consideramos free trial y devolvemos su periodo. */
private fun pruebaDe(oferta: ProductDetails.SubscriptionOfferDetails): String? {
    val primera = oferta.pricingPhases.pricingPhaseList.firstOrNull() ?: return null
    if (primera.priceAmountMicros != 0L) return null
    val dias = periodoEnDias(primera.billingPeriod) ?: return "Incluye prueba gratis"
    return "Incluye $dias días gratis"
}

/** Convierte ISO 8601 (ej. "P7D", "P1M") a días aproximados para mostrar. */
private fun periodoEnDias(iso: String): Int? {
    val regex = Regex("P(?:(\\d+)D)?(?:(\\d+)W)?(?:(\\d+)M)?(?:(\\d+)Y)?")
    val match = regex.matchEntire(iso) ?: return null
    val (d, w, m, y) = match.destructured
    return d.toIntOrNull() ?: w.toIntOrNull()?.let { it * 7 }
        ?: m.toIntOrNull()?.let { it * 30 } ?: y.toIntOrNull()?.let { it * 365 }
}
