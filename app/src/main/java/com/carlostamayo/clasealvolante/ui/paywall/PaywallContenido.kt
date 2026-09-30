package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.ui.ads.PublicidadPausada
import com.carlostamayo.clasealvolante.ui.theme.coloresApp

private val beneficios = listOf(
    "Sin publicidad en toda la app",
    "Agenda con recordatorios automáticos",
    "Evidencia fotográfica respaldada en Drive",
    "Sincronización entre celular y tablet",
    "Soporte directo y nuevas funciones"
)

/**
 * Lo que se ve al quitar la publicidad, sin Play ni AdMob adentro (así se
 * puede dibujar en las capturas). [planes] es null mientras Play responde.
 */
@Composable
internal fun PaywallContenido(
    planes: List<PlanVista>?,
    error: String?,
    cargaFallida: Boolean,
    onComprar: (LicenseState.Plan) -> Unit,
    onReintentar: () -> Unit,
    onVerVideo: () -> Unit,
    onRestaurar: () -> Unit,
    onVolver: (() -> Unit)?,
    onCerrarSesion: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CabeceraPaywall()
            TarjetaBeneficios()
            TituloSeccion("Elige tu plan")
            when {
                error != null -> AvisoPlanes(
                    "No pudimos conectar con Google Play",
                    "$error Revisa tu conexión a internet e intenta de nuevo.",
                    onReintentar
                )
                planes.isNullOrEmpty() && cargaFallida -> AvisoPlanes(
                    "No se pudieron cargar los planes",
                    "Los precios los entrega Google Play. Revisa tu conexión y que " +
                        "la app esté instalada desde Play Store con tu cuenta de Google.",
                    onReintentar
                )
                planes.isNullOrEmpty() -> CargandoPlanes()
                else -> planes.forEach { TarjetaPlan(it) { onComprar(it.plan) } }
            }
            ComoSePaga()
            TarjetaVideo(onVerVideo)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onRestaurar) { Text("Ya pagué, restaurar compra") }
                onVolver?.let { TextButton(onClick = it) { Text("Seguir con publicidad") } }
                TextButton(onClick = onCerrarSesion) { Text("Cerrar sesión") }
            }
        }
    }
}

/** Logo sobre el degradado azul, con el nombre y la promesa. */
@Composable
private fun CabeceraPaywall() {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro))
            .padding(vertical = 28.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(R.drawable.logo_volante),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = 60.dp).size(200.dp).rotate(18f)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(84.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.logo_volante),
                    contentDescription = "Logo de Clase al Volante",
                    tint = MaterialTheme.coloresApp.heroCarro.first(),
                    modifier = Modifier.size(58.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Clase al Volante",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Trabaja sin anuncios. Todo lo demás sigue igual.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TarjetaBeneficios() {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            beneficios.forEach { texto ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.coloresApp.exito,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(texto, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun TituloSeccion(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun TarjetaPlan(plan: PlanVista, onClick: () -> Unit) {
    val esquema = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (plan.destacado) esquema.primaryContainer else esquema.surfaceContainerLow
        ),
        border = if (plan.destacado) androidx.compose.foundation.BorderStroke(2.dp, esquema.primary) else null
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    plan.titulo,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                plan.etiqueta?.let {
                    Surface(
                        shape = CircleShape,
                        color = if (plan.destacado) esquema.primary else esquema.secondaryContainer,
                        contentColor = if (plan.destacado) esquema.onPrimary else esquema.onSecondaryContainer
                    ) {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(plan.precio, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text(
                    plan.periodo,
                    style = MaterialTheme.typography.bodyLarge,
                    color = esquema.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            plan.prueba?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = esquema.primary, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(14.dp))
            if (plan.destacado) {
                Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(plan.textoBoton)
                }
            } else {
                FilledTonalButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(plan.textoBoton)
                }
            }
        }
    }
}

@Composable
private fun CargandoPlanes() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(
            "Consultando precios en Google Play…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AvisoPlanes(titulo: String, texto: String, onReintentar: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.coloresApp.avisoContainer)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.coloresApp.onAvisoContainer
            )
            Spacer(Modifier.height(6.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.coloresApp.onAvisoContainer)
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onReintentar,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.coloresApp.onAvisoContainer),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.coloresApp.onAvisoContainer)
            ) { Text("Reintentar") }
        }
    }
}

/** Los tres pasos del pago, para que nadie se quede sin saber cómo se paga. */
@Composable
private fun ComoSePaga() {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("¿Cómo se paga?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            PasoPago(Icons.Rounded.TouchApp, "1", "Toca el botón del plan que quieras.")
            PasoPago(
                Icons.Rounded.CreditCard, "2",
                "Se abre la ventana de pago de Google Play. Pagas con el método de tu " +
                    "cuenta de Google: tarjeta, saldo de Google Play u otro que tengas."
            )
            PasoPago(
                Icons.Rounded.Lock, "3",
                "Confirmas y listo: la publicidad se quita al instante y el recibo te llega al correo."
            )
            Text(
                "Los planes se cancelan cuando quieras en Play Store → Pagos y suscripciones.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PasoPago(icono: ImageVector, numero: String, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icono,
                contentDescription = "Paso $numero",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** La alternativa gratis: un video a cambio de un rato sin publicidad. */
@Composable
private fun TarjetaVideo(onVerVideo: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.PlayCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "¿Solo por un rato?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    "Mira un video corto y usa la app ${PublicidadPausada.DURACION_MINUTOS} minutos sin publicidad.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onVerVideo,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) { Text("Ver") }
        }
    }
}
