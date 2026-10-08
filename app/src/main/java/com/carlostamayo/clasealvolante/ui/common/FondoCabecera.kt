package com.carlostamayo.clasealvolante.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PriceCheck
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.R

/** Una figura del fondo: una imagen de la app (carro, moto, volante) o un ícono. */
sealed interface Figura {
    data class Imagen(@DrawableRes val recurso: Int) : Figura
    data class Icono(val vector: ImageVector) : Figura
}

/**
 * Las cuatro siluetas del fondo de cada pestaña, relacionadas con lo que
 * muestra: grande a la derecha, arriba al centro, en la esquina y chica a la
 * izquierda.
 */
enum class TemaCabecera(val figuras: List<Figura>) {
    INICIO(listOf(
        Figura.Imagen(R.drawable.hero_carro), Figura.Imagen(R.drawable.hero_moto),
        Figura.Imagen(R.drawable.logo_volante), Figura.Icono(Icons.Rounded.Traffic)
    )),
    CALENDARIO(listOf(
        Figura.Icono(Icons.Rounded.CalendarMonth), Figura.Icono(Icons.Rounded.Schedule),
        Figura.Icono(Icons.Rounded.Alarm), Figura.Icono(Icons.Rounded.EventAvailable)
    )),
    ALUMNOS(listOf(
        Figura.Icono(Icons.Rounded.School), Figura.Icono(Icons.Rounded.Groups),
        Figura.Icono(Icons.AutoMirrored.Rounded.MenuBook), Figura.Icono(Icons.Rounded.Badge)
    )),
    PAGOS(listOf(
        Figura.Icono(Icons.Rounded.Payments), Figura.Icono(Icons.Rounded.AccountBalanceWallet),
        Figura.Icono(Icons.Rounded.Savings), Figura.Icono(Icons.Rounded.CreditCard)
    )),
    CUENTA(listOf(
        Figura.Icono(Icons.Rounded.AccountCircle), Figura.Icono(Icons.Rounded.Settings),
        Figura.Icono(Icons.Rounded.Notifications), Figura.Icono(Icons.Rounded.Verified)
    )),

    // --- Secciones que se abren desde Inicio ---
    RESERVAS(listOf(
        Figura.Icono(Icons.Rounded.EventAvailable), Figura.Icono(Icons.Rounded.Link),
        Figura.Icono(Icons.Rounded.PhoneAndroid), Figura.Icono(Icons.Rounded.CheckCircle)
    )),
    AVISOS(listOf(
        Figura.Icono(Icons.AutoMirrored.Rounded.Send), Figura.Icono(Icons.AutoMirrored.Rounded.Chat),
        Figura.Icono(Icons.Rounded.Campaign), Figura.Icono(Icons.Rounded.Schedule)
    )),
    REGISTROS(listOf(
        Figura.Icono(Icons.Rounded.PhotoLibrary), Figura.Icono(Icons.Rounded.CameraAlt),
        Figura.Icono(Icons.Rounded.Cloud), Figura.Icono(Icons.Rounded.Image)
    )),
    COTIZACIONES(listOf(
        Figura.Icono(Icons.Rounded.RequestQuote), Figura.Icono(Icons.Rounded.PriceCheck),
        Figura.Icono(Icons.Rounded.Calculate), Figura.Icono(Icons.Rounded.Share)
    )),
    TEORIA(listOf(
        Figura.Icono(Icons.AutoMirrored.Rounded.MenuBook), Figura.Icono(Icons.Rounded.Quiz),
        Figura.Icono(Icons.Rounded.Lightbulb), Figura.Icono(Icons.Rounded.Traffic)
    )),
    INSCRIPCIONES(listOf(
        Figura.Icono(Icons.Rounded.PersonAdd), Figura.Icono(Icons.Rounded.HowToReg),
        Figura.Icono(Icons.Rounded.Link), Figura.Icono(Icons.Rounded.Description)
    )),
    ALUMNO(listOf(
        Figura.Icono(Icons.Rounded.School), Figura.Icono(Icons.Rounded.Badge),
        Figura.Icono(Icons.Rounded.Payments), Figura.Icono(Icons.Rounded.EventAvailable)
    )),
    VEHICULOS(listOf(
        Figura.Imagen(R.drawable.hero_carro), Figura.Imagen(R.drawable.hero_moto),
        Figura.Icono(Icons.Rounded.Key), Figura.Icono(Icons.Rounded.Speed)
    )),
    PICO_Y_PLACA(listOf(
        Figura.Icono(Icons.Rounded.Traffic), Figura.Imagen(R.drawable.hero_carro),
        Figura.Icono(Icons.Rounded.Today), Figura.Icono(Icons.Rounded.Block)
    )),
    AYUDA(listOf(
        Figura.Icono(Icons.AutoMirrored.Rounded.HelpOutline), Figura.Icono(Icons.Rounded.Lightbulb),
        Figura.Icono(Icons.Rounded.TouchApp), Figura.Icono(Icons.AutoMirrored.Rounded.MenuBook)
    )),

    // --- Subsecciones de Cuenta ---
    HORARIO(listOf(
        Figura.Icono(Icons.Rounded.Schedule), Figura.Icono(Icons.Rounded.Timer),
        Figura.Icono(Icons.Rounded.CalendarMonth), Figura.Icono(Icons.Rounded.Traffic)
    )),
    RECORDATORIOS(listOf(
        Figura.Icono(Icons.Rounded.NotificationsActive), Figura.Icono(Icons.Rounded.Alarm),
        Figura.Icono(Icons.Rounded.Notifications), Figura.Icono(Icons.Rounded.Schedule)
    )),
    MENSAJES(listOf(
        Figura.Icono(Icons.AutoMirrored.Rounded.Chat), Figura.Icono(Icons.Rounded.Forum),
        Figura.Icono(Icons.AutoMirrored.Rounded.Send), Figura.Icono(Icons.Rounded.Sms)
    )),
    FORMULARIO(listOf(
        Figura.Icono(Icons.Rounded.Description), Figura.Icono(Icons.Rounded.EditNote),
        Figura.Icono(Icons.Rounded.Checklist), Figura.Icono(Icons.Rounded.HowToReg)
    )),
    CONTACTO(listOf(
        Figura.Icono(Icons.Rounded.Map), Figura.Icono(Icons.Rounded.Navigation),
        Figura.Icono(Icons.Rounded.Phone), Figura.Icono(Icons.Rounded.Place)
    )),
    RESPALDO(listOf(
        Figura.Icono(Icons.Rounded.Backup), Figura.Icono(Icons.Rounded.CloudUpload),
        Figura.Icono(Icons.Rounded.Restore), Figura.Icono(Icons.Rounded.Save)
    ))
}

/** Dónde va cada figura (desde la esquina de arriba a la derecha) y cuánto se gira. */
private data class Hueco(val x: Dp, val y: Dp, val ancho: Dp, val icono: Dp, val giro: Float)

private val huecos = listOf(
    Hueco(44.dp, 66.dp, ancho = 176.dp, icono = 124.dp, giro = -6f),
    Hueco((-146).dp, 4.dp, ancho = 88.dp, icono = 84.dp, giro = 8f),
    Hueco(18.dp, (-10).dp, ancho = 92.dp, icono = 92.dp, giro = 18f),
    Hueco((-236).dp, 14.dp, ancho = 40.dp, icono = 44.dp, giro = -14f)
)

/**
 * En Inicio el saludo tapa casi todo el fondo: las figuras van repartidas a
 * lo ancho de la franja de la barra, separadas, en vez de amontonadas en la
 * esquina. [x] es dónde queda el centro, como fracción del ancho.
 */
private data class HuecoRepartido(val x: Float, val y: Dp, val ancho: Dp, val giro: Float)

private val huecosInicio = listOf(
    HuecoRepartido(0.60f, 8.dp, ancho = 104.dp, giro = -4f),
    HuecoRepartido(0.36f, 22.dp, ancho = 62.dp, giro = 6f),
    HuecoRepartido(0.89f, 2.dp, ancho = 58.dp, giro = 14f),
    HuecoRepartido(0.15f, 40.dp, ancho = 30.dp, giro = -10f)
)

/**
 * Fondo decorativo de la parte de arriba: un degradado suave del azul de la
 * app que se pierde en el fondo, con cuatro siluetas tenues de la pestaña en
 * la esquina derecha. Va detrás de la barra superior; no se lee con TalkBack.
 *
 * En Inicio las siluetas salen de las fotos del hero de Vehículos, pintadas
 * de un solo color; en las demás pestañas son íconos de su tema.
 */
@Composable
fun FondoCabecera(
    modifier: Modifier = Modifier,
    tema: TemaCabecera = TemaCabecera.INICIO,
    alto: Dp = 300.dp
) {
    val esquema = MaterialTheme.colorScheme
    // En oscuro el degradado y las siluetas van más tenues para no encandilar.
    val oscuro = esquema.background.luminance() < 0.5f
    val tinte = esquema.primary.copy(alpha = if (oscuro) 0.06f else 0.09f)
    Box(
        modifier
            .fillMaxWidth()
            .height(alto)
            .background(
                Brush.verticalGradient(
                    listOf(esquema.primaryContainer.copy(alpha = if (oscuro) 0.45f else 0.7f), esquema.background)
                )
            )
    ) {
        if (tema == TemaCabecera.INICIO) {
            FigurasRepartidas(tema.figuras, tinte)
        } else tema.figuras.zip(huecos).forEach { (figura, hueco) ->
            val lugar = Modifier.align(Alignment.TopEnd).offset(x = hueco.x, y = hueco.y)
            when (figura) {
                is Figura.Imagen -> Silueta(figura.recurso, tinte, lugar.width(hueco.ancho).rotate(hueco.giro))
                is Figura.Icono -> Icon(
                    figura.vector, contentDescription = null, tint = tinte,
                    modifier = lugar.size(hueco.icono).rotate(hueco.giro)
                )
            }
        }
    }
}

/**
 * Una pestaña principal con el fondo de siluetas detrás de la barra de
 * arriba. La barra es transparente y se vuelve sólida en cuanto el contenido
 * pasa por debajo. Mismos parámetros que un Scaffold con TopAppBar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConCabecera(
    titulo: String,
    tema: TemaCabecera,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    contenido: @Composable (PaddingValues) -> Unit
) {
    val scrollBarra = TopAppBarDefaults.pinnedScrollBehavior()
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        FondoCabecera(tema = tema)
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBarra.nestedScrollConnection),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(titulo) },
                    navigationIcon = navigationIcon,
                    actions = actions,
                    scrollBehavior = scrollBarra,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            },
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            content = contenido
        )
    }
}

@Composable
private fun FigurasRepartidas(figuras: List<Figura>, tinte: Color) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        figuras.zip(huecosInicio).forEach { (figura, hueco) ->
            val lugar = Modifier
                .offset(x = maxWidth * hueco.x - hueco.ancho / 2, y = hueco.y)
                .width(hueco.ancho)
                .rotate(hueco.giro)
            when (figura) {
                is Figura.Imagen -> Silueta(figura.recurso, tinte, lugar)
                is Figura.Icono -> Icon(
                    figura.vector, contentDescription = null, tint = tinte,
                    modifier = lugar.size(hueco.ancho)
                )
            }
        }
    }
}

@Composable
private fun Silueta(@DrawableRes imagen: Int, color: Color, modifier: Modifier) {
    Image(
        painterResource(imagen),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier
    )
}
