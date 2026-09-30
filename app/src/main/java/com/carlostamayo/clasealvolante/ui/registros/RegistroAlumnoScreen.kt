@file:OptIn(ExperimentalFoundationApi::class)

package com.carlostamayo.clasealvolante.ui.registros

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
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

private const val MAX_SLOTS = 6
private const val GRID_COLS = 2
private const val GRID_ROWS = MAX_SLOTS / GRID_COLS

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

    PantallaConCabecera(
        titulo = alumno?.nombre ?: "Registro",
        tema = TemaCabecera.REGISTROS,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
            }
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
                        Icons.Rounded.Delete,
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
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                        },
                        headlineContent = { Text("Tomar foto con la cámara") },
                        modifier = Modifier.clickable {
                            slotPendiente = null
                            onTomarFoto(alumnoId, slot)
                        }
                    )
                    ListItem(
                        leadingContent = {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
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
internal fun CabeceraRegistro(alumno: AlumnoEntity, totalFotos: Int) {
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
internal fun SlotMedio(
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
                        Icons.Rounded.PlayArrow,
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
                    Icons.Rounded.Delete,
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
                Icon(Icons.Rounded.Add, contentDescription = "Agregar")
                Text(
                    if (perdido) "Volver a agregar" else "Agregar",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/** Resultado de copiar un Uri local: ruta y tipo detectado. */
internal data class MedioCopiado(val path: String, val tipo: TipoMedio)

/**
 * Lee el contenido del Uri (galería) y lo escribe en almacenamiento interno.
 * Detecta si es foto o video por su MIME type del ContentResolver y elige la
 * extensión correspondiente. Se llama desde el ViewModel, en IO.
 */
internal fun copiarUriAArchivoLocal(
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
