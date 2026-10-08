package com.carlostamayo.clasealvolante.ui.onboarding

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.ui.common.CirculosDeFondo
import com.carlostamayo.clasealvolante.ui.common.IlustracionMascota
import com.carlostamayo.clasealvolante.ui.theme.coloresApp

/*
 * Escenas de la bienvenida: el objeto del que habla cada página (carro,
 * calendario, semáforo, cámara...) en grande y al frente, sobre el azul del
 * logo, y detrás, más pequeño, un personaje de los avatares (personas y
 * animales mezclados). Los colores de los objetos son fijos porque van
 * siempre sobre el degradado azul.
 */

private val Blanco = Color.White
private val Azul = Color(0xFF1767E0)
private val AzulOscuro = Color(0xFF0A3A8A)
private val Verde = Color(0xFF12A594)
private val Ambar = Color(0xFFFFB020)
private val Coral = Color(0xFFFF6B5A)
private val AmarilloPlaca = Color(0xFFFFD23F)
private val Tinta = Color(0xFF1B2433)
private val GrisSuave = Color(0xFFE6ECF5)

/** Primera página: solo el zorro, de presentación. */
@Composable
internal fun EscenaPresentacion() = IlustracionMascota(
    imagen = R.drawable.avatar_zorro,
    modifier = Modifier.fillMaxSize(),
    forma = RoundedCornerShape(32.dp),
    margen = 20
)

/**
 * Fondo azul, el personaje pequeño abajo a la derecha y, encima de todo, el
 * objeto con un resplandor blanco detrás para que sea lo primero que se ve.
 */
@Composable
private fun Escena(@DrawableRes personaje: Int, objeto: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro))
    ) {
        CirculosDeFondo(Modifier.fillMaxSize())
        Image(
            painterResource(personaje),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomEnd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).size(width = 100.dp, height = 112.dp)
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 72.dp)
                .background(Brush.radialGradient(listOf(Blanco.copy(alpha = 0.28f), Color.Transparent))),
            contentAlignment = Alignment.Center,
            content = objeto
        )
    }
}

/** Tarjeta blanca "pegada" sobre la escena, con sombra marcada. */
@Composable
private fun Ficha(modifier: Modifier = Modifier, giro: Float = 0f, contenido: @Composable () -> Unit) {
    Box(
        modifier
            .rotate(giro)
            .shadow(16.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Blanco)
    ) { contenido() }
}

@Composable
private fun Burbuja(icono: ImageVector, fondo: Color, modifier: Modifier = Modifier, tam: Dp = 46.dp) {
    Box(
        modifier
            .size(tam)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .background(fondo)
            .border(3.dp, Blanco, CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icono, contentDescription = null, tint = Blanco, modifier = Modifier.size(tam * 0.52f)) }
}

@Composable
private fun Linea(ancho: Dp, color: Color = GrisSuave, alto: Dp = 9.dp) {
    Box(Modifier.width(ancho).height(alto).clip(CircleShape).background(color))
}

/** Celular de la escena, con la pantalla que se le pase. */
@Composable
private fun Celular(giro: Float, pantalla: @Composable () -> Unit) {
    Box(
        Modifier
            .rotate(giro)
            .size(width = 128.dp, height = 200.dp)
            .shadow(18.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(Tinta)
            .padding(8.dp)
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(19.dp))) { pantalla() }
    }
}

// --- Una escena por página ---

@Composable
internal fun EscenaCalendario() = Escena(R.drawable.avatar_instructora_1) {
    Ficha(Modifier.fillMaxWidth().widthIn(max = 210.dp), giro = -4f) {
        Column {
            Box(Modifier.fillMaxWidth().background(Azul).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text("Octubre", color = Blanco, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            // Días con clase (azul carro, verde moto) y hoy en ámbar.
            val marcas = mapOf(3 to Azul, 6 to Verde, 9 to Azul, 11 to Ambar, 15 to Verde, 18 to Azul, 22 to Verde, 26 to Azul)
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                repeat(4) { fila ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(7) { col ->
                            Box(Modifier.size(19.dp).clip(CircleShape).background(marcas[fila * 7 + col] ?: GrisSuave))
                        }
                    }
                }
            }
        }
    }
    Burbuja(Icons.Rounded.Schedule, Ambar, Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-6).dp))
    Burbuja(Icons.Rounded.CheckCircle, Verde, Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = 6.dp), tam = 40.dp)
}

/** El carro es el protagonista: grande al frente, con el semáforo y la placa. */
@Composable
internal fun EscenaPicoYPlaca() = Escena(R.drawable.avatar_gato) {
    // Semáforo en verde.
    Column(
        Modifier
            .align(Alignment.TopStart)
            .shadow(14.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Tinta)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        listOf(Coral.copy(alpha = 0.25f), Ambar.copy(alpha = 0.25f), Color(0xFF3DDC84)).forEach {
            Box(Modifier.size(30.dp).clip(CircleShape).background(it))
        }
    }
    // Placa amarilla.
    Column(
        Modifier
            .align(Alignment.TopEnd)
            .rotate(7f)
            .shadow(10.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(AmarilloPlaca)
            .border(3.dp, Tinta, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("ABC 123", color = Tinta, fontWeight = FontWeight.Black, fontSize = 16.sp, softWrap = false, maxLines = 1)
        Text("BOGOTÁ", color = Tinta, fontWeight = FontWeight.Bold, fontSize = 8.sp)
    }
    Image(
        painterResource(R.drawable.hero_carro),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().offset(x = (-4).dp).height(124.dp)
    )
}

@Composable
internal fun EscenaEvidencias() = Escena(R.drawable.avatar_instructor_3) {
    Celular(giro = -5f) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFDDE9FF)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(12.dp))
            Image(
                painterResource(R.drawable.avatar_instructora_3),
                contentDescription = null,
                modifier = Modifier.size(84.dp).clip(CircleShape).background(Blanco)
            )
            Box(
                Modifier.padding(bottom = 12.dp).size(40.dp).clip(CircleShape).background(Blanco)
                    .border(5.dp, Azul, CircleShape)
            )
        }
    }
    Burbuja(Icons.Rounded.CloudDone, Verde, Modifier.align(Alignment.TopEnd))
    Burbuja(Icons.Rounded.CameraAlt, Coral, Modifier.align(Alignment.BottomStart))
}

@Composable
internal fun EscenaAlumnos() = Escena(R.drawable.avatar_leon) {
    Ficha(Modifier.fillMaxWidth().widthIn(max = 210.dp), giro = 3f) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painterResource(R.drawable.avatar_instructor_1),
                    contentDescription = null,
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFD8E4FF))
                )
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Linea(88.dp, Tinta.copy(alpha = 0.75f))
                    Linea(60.dp)
                }
            }
            Text("Clases 6 de 10", color = Tinta, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(GrisSuave)) {
                Box(Modifier.fillMaxWidth(0.6f).height(10.dp).clip(CircleShape).background(Verde))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Linea(52.dp, Azul.copy(alpha = 0.3f), alto = 18.dp)
                Linea(52.dp, Verde.copy(alpha = 0.3f), alto = 18.dp)
            }
        }
    }
}

@Composable
internal fun EscenaPagos() = Escena(R.drawable.avatar_instructor_5) {
    Box(Modifier.size(width = 210.dp, height = 176.dp)) {
        // Billetes en abanico.
        listOf(-14f to 0.dp, -4f to 10.dp, 6f to 20.dp).forEach { (giro, y) ->
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 4.dp, y = y + 6.dp)
                    .rotate(giro)
                    .size(width = 156.dp, height = 78.dp)
                    .shadow(10.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2FBF71))
                    .border(3.dp, Color(0xFF1E9A57), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AttachMoney, contentDescription = null, tint = Blanco, modifier = Modifier.size(42.dp))
            }
        }
        // Monedas.
        listOf(0.dp, 12.dp).forEach { x ->
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = -x, y = -x / 2)
                    .size(48.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Ambar)
                    .border(4.dp, Color(0xFFE08E00), CircleShape)
            )
        }
        Box(
            Modifier.align(Alignment.BottomStart).shadow(6.dp, CircleShape).clip(CircleShape).background(Blanco)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text("$ 1.250.000", color = AzulOscuro, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
    }
}

@Composable
internal fun EscenaReservas() = Escena(R.drawable.avatar_instructora_5) {
    // Celular con la agenda: horas libres (verde) y apartadas (azul).
    Celular(giro = 4f) {
        Column(
            Modifier.fillMaxSize().background(Blanco).padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Linea(64.dp, Tinta.copy(alpha = 0.6f))
            listOf(Verde, Azul, Verde, Verde, Azul, Verde).forEachIndexed { i, color ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Linea(14.dp, GrisSuave, alto = 6.dp)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (i == 2) color else color.copy(alpha = 0.3f))
                    )
                }
            }
        }
    }
    Burbuja(Icons.Rounded.Link, Ambar, Modifier.align(Alignment.TopStart))
    Burbuja(Icons.Rounded.CheckCircle, Verde, Modifier.align(Alignment.BottomEnd))
}

@Composable
internal fun EscenaPerfil() = Escena(R.drawable.avatar_panda) {
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Image(
            painterResource(R.drawable.avatar_instructora_2),
            contentDescription = null,
            modifier = Modifier
                .size(146.dp)
                .shadow(16.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF2FBF9F))
                .border(6.dp, Blanco, CircleShape)
        )
        // Los colores para el círculo del perfil.
        listOf(Azul to Alignment.TopStart, Coral to Alignment.TopEnd, Ambar to Alignment.BottomStart).forEach { (c, a) ->
            Box(Modifier.align(a).size(32.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(c).border(3.dp, Blanco, CircleShape))
        }
        Burbuja(Icons.Rounded.PhotoCamera, AzulOscuro, Modifier.align(Alignment.BottomEnd).offset(x = (-8).dp, y = (-8).dp))
    }
}
