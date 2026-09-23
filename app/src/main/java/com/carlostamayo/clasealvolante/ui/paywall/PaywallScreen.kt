package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.safeDrawingPadding
import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.billingclient.api.ProductDetails
import com.carlostamayo.clasealvolante.data.auth.AuthRepository
import com.carlostamayo.clasealvolante.data.billing.BillingIds
import com.carlostamayo.clasealvolante.data.billing.BillingManager
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import kotlinx.coroutines.launch

private val beneficios = listOf(
    "Sin publicidad en toda la app",
    "Apoya el desarrollo de nuevas funciones",
    "Agenda con recordatorios automáticos",
    "Evidencia fotográfica respaldada en Drive",
    "Sincronización entre celular y tablet",
    "Soporte directo"
)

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Clase al Volante",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Quita la publicidad con un pago único (1 mes) o una suscripción",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            beneficios.forEach { texto ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(texto, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer(Modifier.height(24.dp))

            when {
                estado is LicenseState.ErrorConexion -> ErrorBox(estado.mensaje) {
                    scope.launch { billing.refrescarEstado() }
                }
                producto == null -> Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                else -> PlanesDisponibles(
                    producto = producto!!,
                    onComprar = { plan ->
                        (context as? Activity)?.let { billing.comprar(it, plan) }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))

            // Alternativa gratuita: video recompensado a cambio de 24 h sin
            // publicidad. Se precarga al entrar a esta pantalla.
            androidx.compose.runtime.LaunchedEffect(Unit) {
                com.carlostamayo.clasealvolante.ui.ads.RewardedAds.precargar(context)
            }
            OutlinedButton(
                onClick = {
                    (context as? Activity)?.let {
                        com.carlostamayo.clasealvolante.ui.ads.RewardedAds.mostrar(it)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("🎬 Ver un video y quitar la publicidad 24 h") }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { scope.launch { billing.refrescarEstado() } }) {
                Text("Ya pagué, restaurar compra")
            }
            if (onVolver != null) {
                TextButton(onClick = onVolver) {
                    Text("Seguir con publicidad")
                }
            }
            TextButton(onClick = { scope.launch { auth.logout() } }) {
                Text("Cerrar sesión")
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "El cobro lo gestiona Google Play. Puedes cancelar en cualquier " +
                    "momento desde Play Store > Suscripciones.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun PlanesDisponibles(
    producto: ProductDetails,
    onComprar: (LicenseState.Plan) -> Unit
) {
    val ofertas = producto.subscriptionOfferDetails.orEmpty()
    val mensual = ofertas.firstOrNull { it.basePlanId == BillingIds.PLAN_MENSUAL }
    val anual = ofertas.firstOrNull { it.basePlanId == BillingIds.PLAN_ANUAL }
    val unico = ofertas.firstOrNull { it.basePlanId == BillingIds.PLAN_UNICO }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        unico?.let {
            PlanCard(
                titulo = "Pago único",
                precio = precioDe(it),
                periodo = "por 1 mes",
                destacado = false,
                ahorroTexto = "Sin renovación",
                trialTexto = null,
                textoBoton = "Comprar 1 mes",
                onClick = { onComprar(LicenseState.Plan.UNICO) }
            )
        }
        anual?.let {
            PlanCard(
                titulo = "Anual",
                precio = precioDe(it),
                periodo = "por año",
                destacado = true,
                ahorroTexto = "Mejor precio",
                trialTexto = trialDe(it),
                onClick = { onComprar(LicenseState.Plan.ANUAL) }
            )
        }
        mensual?.let {
            PlanCard(
                titulo = "Mensual",
                precio = precioDe(it),
                periodo = "por mes",
                destacado = false,
                ahorroTexto = null,
                trialTexto = trialDe(it),
                onClick = { onComprar(LicenseState.Plan.MENSUAL) }
            )
        }
    }
}

@Composable
private fun PlanCard(
    titulo: String,
    precio: String,
    periodo: String,
    destacado: Boolean,
    ahorroTexto: String?,
    trialTexto: String?,
    onClick: () -> Unit,
    textoBoton: String = "Suscribirme"
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = if (destacado) CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) else CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (ahorroTexto != null) {
                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            ahorroTexto,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    precio,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    periodo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            if (trialTexto != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    trialTexto,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                colors = if (destacado) ButtonDefaults.buttonColors() else
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
            ) { Text(textoBoton) }
        }
    }
}

@Composable
private fun ErrorBox(mensaje: String, onReintentar: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(mensaje, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onReintentar) { Text("Reintentar") }
        }
    }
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
private fun trialDe(oferta: ProductDetails.SubscriptionOfferDetails): String? {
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
    return d.toIntOrNull()?.let { it } ?: w.toIntOrNull()?.let { it * 7 }
        ?: m.toIntOrNull()?.let { it * 30 } ?: y.toIntOrNull()?.let { it * 365 }
}
