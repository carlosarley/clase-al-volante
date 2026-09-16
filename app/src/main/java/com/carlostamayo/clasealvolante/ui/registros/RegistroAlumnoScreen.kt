@file:OptIn(ExperimentalFoundationApi::class)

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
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

private const val MAX_SLOTS = 6
private const val GRID_COLS = 2
private const val GRID_ROWS = MAX_SLOTS / GRID_COLS

class RegistroAlumnoViewModel(
    alumnoRepo: AlumnoRepository,
    private val fotoRepo: RegistroFotoRepository,
    private val sesionRepo: SesionRepository,
    val alumnoId: Long,
) : ViewModel() {
    val alumno = alumnoRepo.observarAlumno(alumnoId)
    val fotos = fotoRepo.observarFotos(alumnoId)
    val fotosEvidencia = sesionRepo.contarFotosEvidenciaDeAlumno(alumnoId)

    fun eliminar(foto: RegistroFotoEntity) {
        viewModelScope.launch { fotoRepo.eliminar(foto) }
    }

    fun eliminarTodasLasFotos() {
        viewModelScope.launch {
            fotoRepo.eliminarTodasDe(alumnoId)
            sesionRepo.eliminarFotosEvidenciaDeAlumno(alumnoId)
        }
    }

    /**
     * Copia el medio (foto o video) seleccionado en galería al almacenamiento
     * interno y lo registra en el slot. La copia se hace en IO para no
     * bloquear el hilo principal con archivos potencialmente grandes.
     */
    fun guardarDesdeGaleria(context: Context, slot: Int, uri: Uri) {
        viewModelScope.launch {
            val resultado = withContext(Dispatchers.IO) {
                copiarUriAArchivoLocal(context, alumnoId, slot, uri)
            }
            if (resultado != null) {
                fotoRepo.guardar(alumnoId, slot, resultado.path, resultado.tipo)
            }
        }
    }

    companion object {
        fun factory(
            a: AlumnoRepository,
            f: RegistroFotoRepository,
            s: SesionRepository,
            alumnoId: Long
        ) = viewModelFactory {
            initializer { RegistroAlumnoViewModel(a, f, s, alumnoId) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistroAlumnoScreen(
    alumnoId: Long,
    alumnoRepo: AlumnoRepository,
    fotoRepo: RegistroFotoRepository,
    sesionRepo: SesionRepository,
    onTomarFoto: (alumnoId: Long, slot: Int) -> Unit,
    onVolver: () -> Unit
) {
    val vm: RegistroAlumnoViewModel = viewModel(
        factory = RegistroAlumnoViewModel.factory(alumnoRepo, fotoRepo, sesionRepo, alumnoId)
    )
    val context = LocalContext.current
    val alumno by vm.alumno.collectAsState(initial = null)
    val fotos by vm.fotos.collectAsState(initial = emptyList())
    val fotosEvidencia by vm.fotosEvidencia.collectAsState(initial = 0)

    val fotosPorSlot = remember(fotos) {
        val mapa = HashMap<Int, RegistroFotoEntity>(MAX_SLOTS)
        fotos.forEach { mapa[it.slot] = it }
        mapa
    }

    var ampliadaIndex by remember { mutableStateOf<Int?>(null) }
    var aEliminar by remember { mutableStateOf<RegistroFotoEntity?>(null) }
    var confirmarEliminarTodas by remember { mutableStateOf(false) }
    var slotPendiente by remember { mutableStateOf<Int?>(null) }
    var slotGaleria by remember { mutableStateOf<Int?>(null) }

    val galeriaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_SLOTS)
    ) { uris ->
        val slotInicial = slotGaleria
        slotGaleria = null
        if (uris.isEmpty() || slotInicial == null) return@rememberLauncherForActivityResult

        val ocupados = fotosPorSlot.keys
        val vacios = (0 until MAX_SLOTS).filter { it !in ocupados }
        val orden = buildList {
            if (slotInicial in vacios) add(slotInicial)
            addAll(vacios.filter { it != slotInicial })
        }
        uris.zip(orden).forEach { (uri, slot) ->
            vm.guardarDesdeGaleria(context, slot, uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(alumno?.nombre ?: "Registro") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(scroll)
        ) {
            alumno?.let { CabeceraRegistro(it, fotos.size) }

            Text(
                "Fotos y videos",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (fila in 0 until GRID_ROWS) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (col in 0 until GRID_COLS) {
                            val slot = fila * GRID_COLS + col
                            SlotMedio(
                                medio = fotosPorSlot[slot],
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                onTomar = { slotPendiente = slot },
                                onAmpliar = { f ->
                                    ampliadaIndex = fotos.indexOf(f).takeIf { it >= 0 }
                                },
                                onEliminar = { f -> aEliminar = f }
                            )
                        }
                    }
                }
            }

            val totalFotos = fotos.size + fotosEvidencia
            if (totalFotos > 0) {
                OutlinedButton(
                    onClick = { confirmarEliminarTodas = true },
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("Eliminar todos los medios")
                }
                if (fotosEvidencia > 0) {
                    Text(
                        "Incluye ${fotos.size} de registro y $fotosEvidencia de evidencia del historial.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (confirmarEliminarTodas) {
        AlertDialog(
            onDismissRequest = { confirmarEliminarTodas = false },
            title = { Text("¿Eliminar todos los medios?") },
            text = {
                val mensaje = if (fotosEvidencia > 0) {
                    "Se borrarán ${fotos.size} fotos/videos de registro y $fotosEvidencia fotos " +
                        "de evidencia del historial de ${alumno?.nombre ?: "esta persona"}. " +
                        "Las clases tomadas se conservan, solo desaparecen los medios. " +
                        "No se puede deshacer."
                } else {
                    "Se borrarán ${fotos.size} medios de ${alumno?.nombre ?: "esta persona"}. " +
                        "No se puede deshacer."
                }
                Text(mensaje)
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.eliminarTodasLasFotos()
                    confirmarEliminarTodas = false
                }) { Text("Eliminar todos") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminarTodas = false }) { Text("Cancelar") }
            }
        )
    }

    slotPendiente?.let { slot ->
        AlertDialog(
            onDismissRequest = { slotPendiente = null },
            title = { Text("¿De dónde quieres el medio?") },
            text = {
                Column {
                    ListItem(
                        leadingContent = {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                        },
                        headlineContent = { Text("Tomar foto con la cámara") },
                        modifier = Modifier.clickable {
                            slotPendiente = null
                            onTomarFoto(alumnoId, slot)
                        }
                    )
                    ListItem(
                        leadingContent = {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        },
                        headlineContent = { Text("Elegir foto o video de la galería") },
                        modifier = Modifier.clickable {
                            slotPendiente = null
                            slotGaleria = slot
                            galeriaLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                            )
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { slotPendiente = null }) { Text("Cancelar") }
            }
        )
    }

    ampliadaIndex?.let { indice ->
        if (indice in fotos.indices) {
            VisorMedios(
                medios = fotos,
                indiceInicial = indice,
                onCerrar = { ampliadaIndex = null }
            )
        } else {
            ampliadaIndex = null
        }
    }

    aEliminar?.let { foto ->
        AlertDialog(
            onDismissRequest = { aEliminar = null },
            title = { Text(if (foto.tipoMedio == TipoMedio.VIDEO) "¿Eliminar video?" else "¿Eliminar foto?") },
            text = { Text("Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.eliminar(foto)
                    aEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { aEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun CabeceraRegistro(alumno: AlumnoEntity, totalFotos: Int) {
    val subtitulo = when {
        alumno.tipo == TipoPersona.PROFESOR -> "👨‍🏫 Profesor"
        alumno.terminado -> "✅ Terminó"
        else -> "En proceso"
    }
    Column {
        Text(alumno.nombre, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(
            subtitulo,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("$totalFotos / $MAX_SLOTS medios", modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SlotMedio(
    medio: RegistroFotoEntity?,
    modifier: Modifier = Modifier,
    onTomar: () -> Unit,
    onAmpliar: (RegistroFotoEntity) -> Unit,
    onEliminar: (RegistroFotoEntity) -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (medio != null && medio.path.isNotBlank() && File(medio.path).exists()) {
            // Tanto foto como video usan un bitmap como miniatura (los videos
            // extraen el primer frame con MediaMetadataRetriever). Eso evita
            // tener varios ExoPlayer corriendo en la grilla; el reproductor
            // solo se monta cuando se abre el visor a pantalla completa.
            val thumb by cargarMiniatura(medio.path, medio.tipoMedio)
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = if (medio.tipoMedio == TipoMedio.VIDEO)
                        "Video del registro" else "Foto del registro",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onAmpliar(medio) }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().clickable { onAmpliar(medio) })
            }
            if (medio.tipoMedio == TipoMedio.VIDEO) {
                // Overlay con el icono de play para diferenciar video de foto.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
            }
            IconButton(
                onClick = { onEliminar(medio) },
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Eliminar",
                    modifier = Modifier.padding(2.dp)
                )
            }
        } else {
            val perdido = medio != null && medio.path.isBlank() && medio.driveFileId == null
            Column(
                modifier = Modifier.clickable(onClick = onTomar).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Agregar")
                Text(
                    if (perdido) "Volver a agregar" else "Agregar",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/**
 * Visor a pantalla completa con HorizontalPager. Cada página puede ser foto
 * (con zoom/pan) o video (ExoPlayer con loop). El reproductor solo se monta
 * por página visible; al deslizar se libera y se crea uno nuevo.
 */
@Composable
private fun VisorMedios(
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
                    Icons.Filled.Close,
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
@Composable
private fun PaginaVideo(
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
private fun PaginaFoto(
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

/** Resultado de copiar un Uri local: ruta y tipo detectado. */
private data class MedioCopiado(val path: String, val tipo: TipoMedio)

/**
 * Lee el contenido del Uri (galería) y lo escribe en almacenamiento interno.
 * Detecta si es foto o video por su MIME type del ContentResolver y elige la
 * extensión correspondiente. Se llama desde el ViewModel, en IO.
 */
private fun copiarUriAArchivoLocal(
    context: Context,
    alumnoId: Long,
    slot: Int,
    uri: Uri
): MedioCopiado? = runCatching {
    val mime = context.contentResolver.getType(uri).orEmpty()
    val esVideo = mime.startsWith("video/")
    val ext = if (esVideo) "mp4" else "jpg"
    val destino = File(
        context.filesDir,
        "registro_alumno_${alumnoId}_slot${slot}_${System.currentTimeMillis()}.$ext"
    )
    context.contentResolver.openInputStream(uri)?.use { entrada ->
        FileOutputStream(destino).use { salida ->
            entrada.copyTo(salida)
        }
    } ?: return@runCatching null
    MedioCopiado(
        path = destino.absolutePath,
        tipo = if (esVideo) TipoMedio.VIDEO else TipoMedio.FOTO
    )
}.getOrNull()

/**
 * Miniatura para la grilla: si es foto, usa BitmapFactory con submuestreo;
 * si es video, extrae el primer frame con MediaMetadataRetriever.
 */
@Composable
private fun cargarMiniatura(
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

private fun extraerFrameVideo(archivo: File): ImageBitmap? {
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
private fun cargarBitmapAltaCalidad(path: String?): androidx.compose.runtime.State<ImageBitmap?> {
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
