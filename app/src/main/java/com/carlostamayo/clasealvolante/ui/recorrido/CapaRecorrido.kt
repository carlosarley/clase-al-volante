package com.carlostamayo.clasealvolante.ui.recorrido

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.common.IlustracionMascota

/** Negro translúcido: oscurece igual en tema claro y oscuro. */
private val Velo = Color.Black.copy(alpha = 0.72f)

/**
 * Capa del recorrido guiado: oscurece la pantalla, deja un hueco sobre el
 * elemento del paso actual y pone la tarjeta con la explicación donde haya
 * más espacio (arriba o abajo del hueco). Mientras está activa no deja tocar
 * lo de atrás; el botón atrás del sistema la cierra.
 *
 * Va encima de todo el contenido que tenga elementos marcados con
 * [objetivoRecorrido].
 */
@Composable
fun CapaRecorrido(estado: EstadoRecorrido, modifier: Modifier = Modifier) {
    val indice = estado.indice ?: return
    BackHandler { estado.terminar() }

    val densidad = LocalDensity.current
    // Los objetivos se guardan en coordenadas de ventana; se pasan a las de
    // esta capa restando dónde quedó ella en la ventana.
    var origen by remember { mutableStateOf(Offset.Zero) }
    val margen = with(densidad) { 6.dp.toPx() }

    fun huecoDe(i: Int): Rect? = estado.pasos[i].objetivo
        ?.let { estado.objetivos[it] }
        ?.takeIf { it.width > 0f && it.height > 0f }
        ?.translate(-origen)
        ?.inflate(margen)

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origen = it.positionInWindow() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        val alto = constraints.maxHeight.toFloat()
        val centro = Rect(Offset(constraints.maxWidth / 2f, alto / 2f), Size.Zero)
        val hueco by animateRectAsState(
            targetValue = huecoDe(indice) ?: centro,
            animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
            label = "hueco"
        )
        val radio = with(densidad) { 16.dp.toPx() }
        val borde = with(densidad) { 1.5.dp.toPx() }

        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(Velo)
            if (hueco.width > 0f && hueco.height > 0f) {
                drawRoundRect(
                    color = Color.Black,
                    topLeft = hueco.topLeft,
                    size = hueco.size,
                    cornerRadius = CornerRadius(radio),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = hueco.topLeft,
                    size = hueco.size,
                    cornerRadius = CornerRadius(radio),
                    style = Stroke(borde)
                )
            }
        }

        AnimatedContent(
            targetState = indice,
            transitionSpec = {
                fadeIn(tween(220, delayMillis = 120)) togetherWith fadeOut(tween(120))
            },
            label = "tarjeta"
        ) { i ->
            val objetivo = huecoDe(i)
            val separacion = 16.dp
            val colocacion = when {
                objetivo == null -> Modifier.padding(horizontal = 24.dp)
                // Abajo del hueco si hay más espacio abajo; si no, arriba.
                alto - objetivo.bottom >= objetivo.top -> Modifier.padding(
                    top = with(densidad) { objetivo.bottom.toDp() } + separacion,
                    start = 16.dp,
                    end = 16.dp
                )
                else -> Modifier.padding(
                    bottom = with(densidad) { (alto - objetivo.top).toDp() } + separacion,
                    start = 16.dp,
                    end = 16.dp
                )
            }
            val alineacion = when {
                objetivo == null -> Alignment.Center
                alto - objetivo.bottom >= objetivo.top -> Alignment.TopCenter
                else -> Alignment.BottomCenter
            }
            Box(Modifier.fillMaxSize().then(colocacion), contentAlignment = alineacion) {
                TarjetaPaso(
                    paso = estado.pasos[i],
                    numero = i + 1,
                    total = estado.pasos.size,
                    onSaltar = estado::terminar,
                    onAnterior = estado::anterior,
                    onSiguiente = estado::siguiente
                )
            }
        }
    }
}

@Composable
private fun TarjetaPaso(
    paso: PasoRecorrido,
    numero: Int,
    total: Int,
    onSaltar: () -> Unit,
    onAnterior: () -> Unit,
    onSiguiente: () -> Unit
) {
    val ultimo = numero == total
    Surface(
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Column {
            // Los pasos de presentación traen a la mascota arriba, a todo lo ancho.
            paso.ilustracion?.let {
                IlustracionMascota(
                    imagen = it,
                    modifier = Modifier.fillMaxWidth().height(170.dp),
                    forma = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                )
            }
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)) {
                Text(
                    "$numero de $total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    paso.titulo,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    paso.texto,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!ultimo) {
                        TextButton(onClick = onSaltar) { Text("Saltar") }
                    }
                    Spacer(Modifier.weight(1f))
                    if (numero > 1) {
                        TextButton(onClick = onAnterior) { Text("Atrás") }
                    }
                    Button(onClick = onSiguiente) { Text(if (ultimo) "Listo" else "Siguiente") }
                }
            }
        }
    }
}
