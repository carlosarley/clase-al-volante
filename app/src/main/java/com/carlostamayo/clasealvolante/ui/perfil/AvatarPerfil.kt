package com.carlostamayo.clasealvolante.ui.perfil

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil
import java.io.File

/** Colores para el fondo del círculo; el primero es el azul de la app. */
val ColoresPerfil: List<Color> = listOf(
    Color(0xFF1767E0), // azul
    Color(0xFF12A594), // verde azulado
    Color(0xFF6A4FC8), // violeta
    Color(0xFFE8604C), // coral
    Color(0xFFF2A33A), // ámbar
    Color(0xFF37415A)  // grafito
)

/** Avatares de personas, en el orden en que se ofrecen. */
val AvataresPersonas: List<Pair<String, Int>> = listOf(
    "instructor_1" to R.drawable.avatar_instructor_1,
    "instructora_1" to R.drawable.avatar_instructora_1,
    "instructor_2" to R.drawable.avatar_instructor_2,
    "instructora_2" to R.drawable.avatar_instructora_2,
    "instructor_3" to R.drawable.avatar_instructor_3,
    "instructora_3" to R.drawable.avatar_instructora_3,
    "instructor_4" to R.drawable.avatar_instructor_4,
    "instructora_4" to R.drawable.avatar_instructora_4,
    "instructor_5" to R.drawable.avatar_instructor_5,
    "instructora_5" to R.drawable.avatar_instructora_5
)

/** Avatares de animales, para quien prefiera no poner una cara. */
val AvataresAnimales: List<Pair<String, Int>> = listOf(
    "perro" to R.drawable.avatar_perro,
    "gato" to R.drawable.avatar_gato,
    "panda" to R.drawable.avatar_panda,
    "zorro" to R.drawable.avatar_zorro,
    "leon" to R.drawable.avatar_leon
)

/**
 * Avatares personales: solo se ofrecen a la cuenta del desarrollador
 * ([com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia]).
 */
val AvataresExclusivos: List<Pair<String, Int>> = listOf(
    "yo" to R.drawable.avatar_yo
)

val AvataresPerfil: List<Pair<String, Int>> = AvataresPersonas + AvataresAnimales + AvataresExclusivos

@DrawableRes
fun recursoAvatar(nombre: String?): Int? = AvataresPerfil.firstOrNull { it.first == nombre }?.second

fun colorPerfil(indice: Int): Color = ColoresPerfil.getOrElse(indice) { ColoresPerfil.first() }

/**
 * El círculo del perfil: fondo del color elegido y encima la inicial, el
 * avatar o la foto. Si la foto no se pudo recortar, se tiñe del mismo color
 * para que combine igual.
 */
@Composable
fun AvatarPerfil(
    foto: FotoPerfil,
    inicial: String,
    tamano: Dp,
    modifier: Modifier = Modifier,
    archivoFoto: File? = null,
    /** Si esta cuenta puede ver los [AvataresExclusivos]. */
    exclusivosPermitidos: Boolean = false
) {
    val fondo = colorPerfil(foto.color)
    Box(
        modifier.size(tamano).clip(CircleShape).background(fondo),
        contentAlignment = Alignment.Center
    ) {
        // Un avatar personal elegido en este celular no se le muestra a otra cuenta.
        val avatar = recursoAvatar(foto.avatar)?.takeIf {
            exclusivosPermitidos || AvataresExclusivos.none { e -> e.first == foto.avatar }
        }
        val bitmap = remember(archivoFoto, foto.version) {
            archivoFoto?.takeIf { foto.tipo == TipoFotoPerfil.FOTO && it.exists() }
                ?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
        }
        when {
            foto.tipo == TipoFotoPerfil.FOTO && bitmap != null -> Image(
                bitmap,
                contentDescription = "Foto de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (foto.fotoConFondo) Modifier.tenir(fondo) else Modifier)
            )
            foto.tipo == TipoFotoPerfil.AVATAR && avatar != null -> Image(
                painterResource(avatar),
                contentDescription = "Avatar de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Text(
                inicial.take(1).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (tamano.value * 0.42f).sp
            )
        }
    }
}

/**
 * El personaje del saludo de Inicio, sin círculo: el avatar que eligió el
 * instructor o su foto sin fondo. Con la inicial (o sin nada elegido) sale el
 * zorro de la app.
 */
@Composable
fun RetratoInicio(
    foto: FotoPerfil,
    modifier: Modifier = Modifier,
    archivoFoto: File? = null,
    exclusivosPermitidos: Boolean = false
) {
    val avatar = recursoAvatar(foto.avatar)?.takeIf {
        exclusivosPermitidos || AvataresExclusivos.none { e -> e.first == foto.avatar }
    }
    val bitmap = remember(archivoFoto, foto.version) {
        archivoFoto?.takeIf { foto.tipo == TipoFotoPerfil.FOTO && it.exists() }
            ?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
    }
    when {
        // Foto a la que no se le pudo quitar el fondo: en su círculo de color.
        foto.tipo == TipoFotoPerfil.FOTO && bitmap != null && foto.fotoConFondo -> Box(
            modifier, contentAlignment = Alignment.Center
        ) {
            AvatarPerfil(foto, "", 96.dp, Modifier.border(3.dp, Color.White, CircleShape), archivoFoto)
        }
        foto.tipo == TipoFotoPerfil.FOTO && bitmap != null -> Image(
            bitmap, contentDescription = null, contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter, modifier = modifier
        )
        else -> Image(
            painterResource(
                if (foto.tipo == TipoFotoPerfil.AVATAR && avatar != null) avatar else R.drawable.ilus_inicio
            ),
            contentDescription = null, contentScale = ContentScale.Fit,
            alignment = Alignment.BottomEnd, modifier = modifier
        )
    }
}

/** Pasa la foto a los tonos de [color], conservando luces y sombras. */
private fun Modifier.tenir(color: Color) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(color, blendMode = BlendMode.Color)
        drawRect(color.copy(alpha = 0.25f), blendMode = BlendMode.Multiply)
    }
