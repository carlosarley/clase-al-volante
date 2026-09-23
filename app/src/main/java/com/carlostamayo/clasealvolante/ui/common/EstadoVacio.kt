package com.carlostamayo.clasealvolante.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lo que se ve cuando una lista está vacía: un ícono, qué pasa y, si aplica,
 * el botón para salir de ahí ("Aún no tienes alumnos → Agregar alumno").
 */
@Composable
fun EstadoVacio(
    icono: ImageVector,
    titulo: String,
    texto: String? = null,
    accion: String? = null,
    onAccion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icono,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            titulo,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        texto?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (accion != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAccion) { Text(accion) }
        }
    }
}

/**
 * Tarjetas "fantasma" que laten mientras llegan los datos, con la forma
 * aproximada de lo que va a aparecer. Evitan la pantalla en blanco y el
 * salto brusco cuando cargan.
 */
@Composable
fun ListaCargando(filas: Int = 4, modifier: Modifier = Modifier) {
    val transicion = rememberInfiniteTransition(label = "cargando")
    val opacidad by transicion.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "opacidad"
    )
    Column(
        modifier = modifier.fillMaxWidth().alpha(opacidad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(filas) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Hueso(Modifier.size(44.dp).clip(CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Hueso(Modifier.width(160.dp).height(14.dp))
                        Hueso(Modifier.width(100.dp).height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Hueso(modifier: Modifier, radio: Dp = 6.dp) {
    Box(
        modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(radio))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    )
}
