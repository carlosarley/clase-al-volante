package com.carlostamayo.clasealvolante.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.theme.coloresApp

/**
 * Ilustración de las mascotas (los animales de los avatares, con camisa azul
 * y el volante del logo) sobre el degradado azul del logo, con círculos
 * suaves detrás. La usan la bienvenida, el recorrido guiado y el inicio.
 */
@Composable
fun IlustracionMascota(
    @DrawableRes imagen: Int,
    modifier: Modifier = Modifier,
    forma: Shape = MaterialTheme.shapes.extraLarge,
    /** Aire alrededor del dibujo; abajo va pegado para que "se pare" en el borde. */
    margen: Int = 12
) {
    Box(
        modifier
            .clip(forma)
            .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro)),
        contentAlignment = Alignment.BottomCenter
    ) {
        CirculosDeFondo(Modifier.fillMaxSize())
        Image(
            painterResource(imagen),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = margen.dp, end = margen.dp, top = margen.dp)
        )
    }
}

/** Círculos blancos casi transparentes, como luces detrás de la mascota. */
@Composable
fun CirculosDeFondo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val blanco = Color.White
        // Repartidos hacia las esquinas, no amontonados en el centro.
        drawCircle(blanco.copy(alpha = 0.09f), radius = size.minDimension * 0.34f, center = Offset(size.width * 0.04f, size.height * 0.12f))
        drawCircle(blanco.copy(alpha = 0.07f), radius = size.minDimension * 0.42f, center = Offset(size.width * 0.58f, size.height * 1.02f))
        drawCircle(blanco.copy(alpha = 0.08f), radius = size.minDimension * 0.22f, center = Offset(size.width * 0.96f, size.height * 0.16f))
        drawCircle(blanco.copy(alpha = 0.12f), radius = size.minDimension * 0.035f, center = Offset(size.width * 0.42f, size.height * 0.12f))
        drawCircle(blanco.copy(alpha = 0.12f), radius = size.minDimension * 0.025f, center = Offset(size.width * 0.18f, size.height * 0.78f))
    }
}
