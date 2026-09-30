package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.R

/*
 * La app en pantallas grandes (tablets de 7 y 10", Chromebook/computador,
 * ventanas de Android XR). Con menos de 600 dp de ancho todo queda como en el
 * celular: pestañas abajo. Desde 600 dp las pestañas pasan a un riel a la
 * izquierda y las pantallas de lista se centran con un ancho máximo, para que
 * los renglones no se estiren de lado a lado. El calendario sí usa todo el
 * ancho: ahí más espacio es más semana a la vista.
 */

/** Ancho de ventana según las clases de tamaño de Material. */
enum class AnchoVentana { COMPACTO, MEDIANO, EXPANDIDO }

fun anchoVentana(anchoDp: Int): AnchoVentana = when {
    anchoDp < 600 -> AnchoVentana.COMPACTO
    anchoDp < 840 -> AnchoVentana.MEDIANO
    else -> AnchoVentana.EXPANDIDO
}

@Composable
fun anchoVentanaActual(): AnchoVentana = anchoVentana(LocalConfiguration.current.screenWidthDp)

/** Ancho máximo del contenido de lectura en pantallas grandes. */
val AnchoMaximoContenido: Dp = 760.dp

/** Una pestaña principal: la misma sirve para la barra de abajo y el riel. */
data class Pestana(
    val ruta: String,
    val titulo: String,
    /** Ícono de línea, para cuando la pestaña no está activa. */
    val icono: ImageVector,
    /** Ícono relleno, para la pestaña activa. */
    val iconoActivo: ImageVector = icono,
    val modifier: Modifier = Modifier
)

/** Forma de la barra de pestañas de abajo: solo las esquinas de arriba redondeadas. */
private val FormaBarraPestanas = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Barra de pestañas de abajo (celulares): blanca, con las esquinas de arriba
 * bien redondeadas y una sombra amplia hacia arriba que marca la curva sobre
 * el contenido. La pestaña activa va en el color primario con su ícono
 * relleno; las demás en gris con el de línea, sin píldora de fondo.
 */
@Composable
fun BarraPestanas(
    pestanas: List<Pestana>,
    seleccionada: (String) -> Boolean,
    onPestana: (String) -> Unit,
    icono: @Composable (Pestana, Boolean) -> Unit,
    etiqueta: @Composable (Pestana) -> Unit = { Text(it.titulo) }
) {
    val esquema = MaterialTheme.colorScheme
    NavigationBar(
        modifier = Modifier
            .dropShadow(
                FormaBarraPestanas,
                Shadow(
                    radius = 24.dp,
                    color = Color.Black.copy(alpha = 0.16f),
                    offset = DpOffset(0.dp, (-4).dp)
                )
            )
            .clip(FormaBarraPestanas),
        containerColor = esquema.surfaceContainerLowest,
        tonalElevation = 0.dp
    ) {
        pestanas.forEach { p ->
            val activa = seleccionada(p.ruta)
            NavigationBarItem(
                modifier = p.modifier,
                selected = activa,
                onClick = { onPestana(p.ruta) },
                icon = { icono(p, activa) },
                label = { etiqueta(p) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = esquema.primary,
                    selectedTextColor = esquema.primary,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = esquema.onSurfaceVariant,
                    unselectedTextColor = esquema.onSurfaceVariant
                )
            )
        }
    }
}

/** Ícono de la pestaña: relleno si está activa, de línea si no. */
@Composable
fun IconoPestanaSimple(p: Pestana, activa: Boolean) {
    Icon(if (activa) p.iconoActivo else p.icono, contentDescription = null)
}

/**
 * Riel de pestañas a la izquierda, con el volante del logo arriba. Solo se usa
 * cuando [anchoVentana] no es compacto.
 */
@Composable
fun RielPestanas(
    pestanas: List<Pestana>,
    seleccionada: (String) -> Boolean,
    onPestana: (String) -> Unit,
    icono: @Composable (Pestana, Boolean) -> Unit
) {
    NavigationRail(
        header = {
            Icon(
                painterResource(R.drawable.logo_volante),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    ) {
        Spacer(Modifier.weight(1f))
        pestanas.forEach { p ->
            val activa = seleccionada(p.ruta)
            NavigationRailItem(
                modifier = p.modifier,
                selected = activa,
                onClick = { onPestana(p.ruta) },
                icon = { icono(p, activa) },
                label = { Text(p.titulo) }
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * Pone el riel (si toca) a la izquierda y centra [contenido] con el ancho
 * máximo, salvo que [anchoCompleto] lo pida.
 */
@Composable
fun MarcoAdaptativo(
    ancho: AnchoVentana,
    mostrarRiel: Boolean,
    anchoCompleto: Boolean,
    riel: @Composable () -> Unit,
    contenido: @Composable (Modifier) -> Unit
) {
    if (ancho == AnchoVentana.COMPACTO) {
        contenido(Modifier.fillMaxSize())
        return
    }
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (mostrarRiel) riel()
        Box(
            Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            val limite = if (anchoCompleto) Modifier else Modifier.widthIn(max = AnchoMaximoContenido)
            contenido(limite.fillMaxWidth().fillMaxHeight())
        }
    }
}
