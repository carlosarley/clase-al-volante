
package com.carlostamayo.clasealvolante.ui.registros

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.RegistroFotoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoMedio
import com.carlostamayo.clasealvolante.data.local.entity.TipoPersona
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.RegistroFotoRepository
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Visor a pantalla completa con HorizontalPager. Cada página puede ser foto
 * (con zoom/pan) o video (ExoPlayer con loop). El reproductor solo se monta
 * por página visible; al deslizar se libera y se crea uno nuevo.
 */
@Composable
internal fun VisorMedios(
    medios: List<RegistroFotoEntity>,
    indiceInicial: Int,
    onCerrar: () -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = indiceInicial.coerceIn(0, (medios.size - 1).coerceAtLeast(0)),
        pageCount = { medios.size }
    )
    var escalaActual by remember { mutableFloatStateOf(1f) }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = medios[page]
                if (item.tipoMedio == TipoMedio.VIDEO) {
                    PaginaVideo(
                        path = item.path,
                        activa = page == pagerState.currentPage,
                        onCerrar = onCerrar,
                        onEscalaCambio = { nueva ->
                            if (page == pagerState.currentPage) escalaActual = nueva
                        }
                    )
                } else {
                    PaginaFoto(
                        path = item.path,
                        onCerrar = onCerrar,
                        onEscalaCambio = { nueva ->
                            if (page == pagerState.currentPage) escalaActual = nueva
                        }
                    )
                }
            }

            if (medios.size > 1 && escalaActual <= 1f) {
                Text(
                    "${pagerState.currentPage + 1} / ${medios.size}",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp)
                )
            }

            IconButton(
                onClick = onCerrar,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White
                )
            }
        }
    }
}

/**
 * Reproductor de video con ExoPlayer en loop. Cuando la página no está
 * activa (el usuario deslizó a otra) el player se pausa para no consumir
 * recursos. Al salir de composición se libera (importante: ExoPlayer no es
 * managed y filtra memoria si no se hace).
 *
 * Soporta el mismo zoom/pan que las fotos: pinch para hacer zoom, arrastrar
 * con un dedo cuando hay zoom para encuadrar, doble tap para alternar 1x↔2.5x.
 * Mientras esté a 1x, los gestos no se consumen para que el HorizontalPager
 * pueda detectar el deslizamiento horizontal y cambiar de medio.
 */
// Ocultar los botones de siguiente/anterior del PlayerView es API inestable de Media3.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun PaginaVideo(
    path: String,
    activa: Boolean,
    onCerrar: () -> Unit,
    onEscalaCambio: (Float) -> Unit
) {
    val context = LocalContext.current
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(path) {
        onDispose { player.release() }
    }
    LaunchedEffect(activa) {
        player.playWhenReady = activa
    }

    var escala by remember(path) { mutableFloatStateOf(1f) }
    var offsetX by remember(path) { mutableFloatStateOf(0f) }
    var offsetY by remember(path) { mutableFloatStateOf(0f) }
    LaunchedEffect(escala) { onEscalaCambio(escala) }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = escala,
                    scaleY = escala,
                    translationX = offsetX,
                    translationY = offsetY
                )
                .pointerInput(path) {
                    // Solo consumimos el evento si hay pinch (2+ dedos) o ya
                    // estamos con zoom. A 1x con un dedo los dejamos pasar al
                    // PlayerView (para que muestre/oculte controles y reciba
                    // taps de play/pause) y al Pager (para deslizar de medio).
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val multiTouch = event.changes.size >= 2
                            if (multiTouch || escala > 1f) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (zoom != 1f) {
                                    escala = (escala * zoom).coerceIn(1f, 5f)
                                }
                                if (escala > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(path) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (escala > 1f) {
                                escala = 1f
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                escala = 2.5f
                            }
                        }
                    )
                },
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                }
            },
            update = { view -> view.player = player }
        )
    }
}

@Composable
internal fun PaginaFoto(
    path: String,
    onCerrar: () -> Unit,
    onEscalaCambio: (Float) -> Unit
) {
    val bitmap by cargarBitmapAltaCalidad(path)

    var escala by remember(path) { mutableFloatStateOf(1f) }
    var offsetX by remember(path) { mutableFloatStateOf(0f) }
    var offsetY by remember(path) { mutableFloatStateOf(0f) }

    LaunchedEffect(escala) { onEscalaCambio(escala) }

    Box(modifier = Modifier.fillMaxSize()) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Foto ampliada",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = escala,
                        scaleY = escala,
                        translationX = offsetX,
                        translationY = offsetY
                    )
                    .pointerInput(path) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val multiTouch = event.changes.size >= 2
                                if (multiTouch || escala > 1f) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f) {
                                        escala = (escala * zoom).coerceIn(1f, 5f)
                                    }
                                    if (escala > 1f) {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(path) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (escala > 1f) {
                                    escala = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    escala = 2.5f
                                }
                            },
                            onTap = { if (escala == 1f) onCerrar() }
                        )
                    }
            )
        } else {
            Text(
                "No se pudo cargar la imagen.",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/**
 * Miniatura para la grilla: si es foto, usa BitmapFactory con submuestreo;
 * si es video, extrae el primer frame con MediaMetadataRetriever.
 */
@Composable
internal fun cargarMiniatura(
    path: String?,
    tipo: TipoMedio
): androidx.compose.runtime.State<ImageBitmap?> {
    val state = remember(path, tipo) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path, tipo) {
        if (path.isNullOrBlank()) { state.value = null; return@LaunchedEffect }
        val archivo = File(path)
        if (!archivo.exists()) { state.value = null; return@LaunchedEffect }
        state.value = withContext(Dispatchers.IO) {
            runCatching {
                if (tipo == TipoMedio.VIDEO) extraerFrameVideo(archivo)
                else {
                    val opciones = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(archivo.absolutePath, opciones)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return state
}

internal fun extraerFrameVideo(archivo: File): ImageBitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(archivo.absolutePath)
        val frame: Bitmap? = retriever.getFrameAtTime(0L)
        frame?.asImageBitmap()
    } catch (e: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
internal fun cargarBitmapAltaCalidad(path: String?): androidx.compose.runtime.State<ImageBitmap?> {
    val state = remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        if (path.isNullOrBlank()) { state.value = null; return@LaunchedEffect }
        val archivo = File(path)
        if (!archivo.exists()) { state.value = null; return@LaunchedEffect }

        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(archivo.absolutePath, medidas)
        val ladoMayor = maxOf(medidas.outWidth, medidas.outHeight)
        var sample = 1
        while (ladoMayor > 0 && ladoMayor / sample > 2048) sample *= 2

        val opciones = BitmapFactory.Options().apply { inSampleSize = sample }
        state.value = runCatching {
            BitmapFactory.decodeFile(archivo.absolutePath, opciones)?.asImageBitmap()
        }.getOrNull()
    }
    return state
}
