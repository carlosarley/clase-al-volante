package com.carlostamayo.clasealvolante.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.ui.theme.coloresApp

/**
 * Aviso de una sola vez cuando no hay vehículos: sin placa registrada la app
 * no puede revisar el Pico y Placa. Si el instructor dice "Ahora no", el
 * recordatorio queda en la franja de Pico y Placa de Inicio.
 */
@Composable
internal fun AvisoAgregarVehiculo(onAgregar: () -> Unit, onAhoraNo: () -> Unit) {
    Dialog(onDismissRequest = onAhoraNo) {
        TarjetaAvisoVehiculo(onAgregar, onAhoraNo)
    }
}

/** El contenido del aviso, aparte del Dialog para poder dibujarlo en capturas. */
@Composable
internal fun TarjetaAvisoVehiculo(onAgregar: () -> Unit, onAhoraNo: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painterResource(R.drawable.hero_carro),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.weight(1.5f)
                    )
                    Image(
                        painterResource(R.drawable.hero_moto),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.weight(1f).height(96.dp)
                    )
                }
            }
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Agrega tu carro o moto",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Con tu vehículo registrado, la app revisa el Pico y Placa de cada " +
                        "clase que agendes y cada mañana te dice cuál puede salir.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onAgregar, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Agregar vehículo")
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onAhoraNo, modifier = Modifier.fillMaxWidth()) {
                    Text("Ahora no")
                }
                Text(
                    "Lo encuentras cuando quieras en Cuenta → Mis vehículos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
