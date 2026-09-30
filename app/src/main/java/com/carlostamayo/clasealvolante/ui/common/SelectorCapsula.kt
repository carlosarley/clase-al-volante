package com.carlostamayo.clasealvolante.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val FormaCapsula = RoundedCornerShape(28.dp)
private val FormaOpcion = RoundedCornerShape(24.dp)

/**
 * Pestañas en forma de cápsula, como el resto de la app (en vez del TabRow
 * cuadrado de Material): cápsula con el degradado azul de la tarjeta de
 * perfil, opciones en blanco y la elegida en una píldora blanca con el texto
 * azul. Con [icono] cada opción lleva su ícono encima del texto.
 */
@Composable
fun <T> SelectorCapsula(
    opciones: List<T>,
    elegida: T,
    onElegir: (T) -> Unit,
    texto: (T) -> String,
    modifier: Modifier = Modifier,
    icono: ((T) -> ImageVector)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(FormaCapsula)
            .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val azul = MaterialTheme.coloresApp.heroCarro.last()
        opciones.forEach { opcion ->
            val activa = opcion == elegida
            val fondo by animateColorAsState(
                if (activa) Color.White else Color.Transparent,
                label = "fondo"
            )
            val color by animateColorAsState(
                if (activa) azul else Color.White.copy(alpha = 0.9f),
                label = "texto"
            )
            Column(
                Modifier
                    .weight(1f)
                    .height(if (icono != null) 56.dp else 44.dp)
                    .clip(FormaOpcion)
                    .background(fondo)
                    .selectable(selected = activa, role = Role.Tab, onClick = { onElegir(opcion) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                icono?.let { Icon(it(opcion), contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) }
                Text(
                    texto(opcion),
                    color = color,
                    style = if (icono != null) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                    fontWeight = if (activa) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}
