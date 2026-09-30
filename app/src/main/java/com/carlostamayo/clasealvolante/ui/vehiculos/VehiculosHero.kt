package com.carlostamayo.clasealvolante.ui.vehiculos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.ui.theme.coloresApp

/**
 * Cabecera de cada pestaña de Vehículos: degradado del color del tipo (azul
 * para carro, verde azulado para moto, los mismos del calendario) con la foto
 * del vehículo a la derecha y cuántos hay registrados a la izquierda.
 */
@Composable
internal fun HeroVehiculo(tipo: TipoVehiculo, cantidad: Int, modifier: Modifier = Modifier) {
    val esMoto = tipo == TipoVehiculo.MOTO
    val colores = if (esMoto) MaterialTheme.coloresApp.heroMoto else MaterialTheme.coloresApp.heroCarro
    Box(
        modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(colores))
    ) {
        // Círculo claro detrás del vehículo: le da profundidad al recorte.
        Box(
            Modifier
                .size(220.dp)
                .align(Alignment.CenterEnd)
                .offset(x = 40.dp, y = 30.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
        )
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = 22.dp).fillMaxWidth(0.42f)
        ) {
            Text(
                if (esMoto) "Motos" else "Carros",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                when (cantidad) {
                    0 -> if (esMoto) "Ninguna registrada" else "Ninguno registrado"
                    1 -> if (esMoto) "1 registrada" else "1 registrado"
                    else -> "$cantidad registrad${if (esMoto) "as" else "os"}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
        Image(
            painter = painterResource(if (esMoto) R.drawable.hero_moto else R.drawable.hero_carro),
            contentDescription = stringResource(
                if (esMoto) R.string.hero_moto_descripcion else R.string.hero_carro_descripcion
            ),
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomEnd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .fillMaxWidth(if (esMoto) 0.5f else 0.62f)
                .fillMaxHeight(if (esMoto) 0.96f else 0.8f)
                .padding(end = 12.dp, bottom = if (esMoto) 6.dp else 14.dp)
        )
    }
}
