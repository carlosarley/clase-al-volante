package com.carlostamayo.clasealvolante.ui.cotizaciones

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import androidx.compose.material.icons.rounded.PriceCheck
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.CotizacionImagenEntity
import com.carlostamayo.clasealvolante.data.repository.CotizacionRepository
import kotlinx.coroutines.launch
import java.io.File

class CotizacionesViewModel(
    private val repo: CotizacionRepository
) : ViewModel() {
    val cotizaciones = repo.observarTodas()

    fun importar(uri: android.net.Uri, titulo: String) {
        viewModelScope.launch { repo.importarDesdeUri(uri, titulo) }
    }

    fun renombrar(cot: CotizacionImagenEntity, nuevoTitulo: String) {
        viewModelScope.launch { repo.renombrar(cot, nuevoTitulo) }
    }

    fun eliminar(cot: CotizacionImagenEntity) {
        viewModelScope.launch { repo.eliminar(cot) }
    }

    companion object {
        fun factory(repo: CotizacionRepository) = viewModelFactory {
            initializer { CotizacionesViewModel(repo) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CotizacionesScreen(
    repo: CotizacionRepository,
    onVolver: () -> Unit
) {
    val vm: CotizacionesViewModel = viewModel(factory = CotizacionesViewModel.factory(repo))
    val context = LocalContext.current
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val cotizacionesCargados by vm.cotizaciones.collectAsState(initial = null)
    val cotizaciones = cotizacionesCargados.orEmpty()

    var ampliada by remember { mutableStateOf<CotizacionImagenEntity?>(null) }
    var aRenombrar by remember { mutableStateOf<CotizacionImagenEntity?>(null) }
    var aEliminar by remember { mutableStateOf<CotizacionImagenEntity?>(null) }

    // Permite seleccionar varias imágenes a la vez para subirlas en lote.
    val galeriaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        uris.forEach { vm.importar(it, titulo = "") }
    }

    PantallaConCabecera(
        titulo = "Cotizaciones",
        tema = TemaCabecera.COTIZACIONES,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                galeriaLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }) {
                Icon(Icons.Rounded.Add, contentDescription = "Agregar cotizaciones")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(
                "Imágenes de precios y paquetes para compartir por WhatsApp a posibles alumnos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (cotizacionesCargados == null) {
                ListaCargando(filas = 3)
            } else if (cotizaciones.isEmpty()) {
                EmptyState(
                    icono = Icons.Rounded.PriceCheck,
                    titulo = "Aún no tienes cotizaciones",
                    descripcion = "Guarda aquí las imágenes de tus precios para mandarlas rápido. Toca el botón + para agregar la primera."
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(cotizaciones, key = { it.id }) { cot ->
                        CotizacionThumb(
                            cot = cot,
                            modifier = Modifier.aspectRatio(1f),
                            onAbrir = { ampliada = cot }
                        )
                    }
                }
            }
        }
    }

    // Visor con compartir y borrar.
    ampliada?.let { cot ->
        VisorCotizacion(
            cot = cot,
            onCerrar = { ampliada = null },
            onCompartir = { compartirImagen(context, File(cot.path), cot.titulo) },
            onRenombrar = { aRenombrar = cot; ampliada = null },
            onEliminar = { aEliminar = cot; ampliada = null }
        )
    }

    aRenombrar?.let { cot ->
        var titulo by remember(cot.id) { mutableStateOf(cot.titulo) }
        AlertDialog(
            onDismissRequest = { aRenombrar = null },
            title = { Text("Cambiar título") },
            text = {
                OutlinedTextField(
                    value = titulo,
                    onValueChange = { titulo = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.renombrar(cot, titulo.trim())
                    aRenombrar = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { aRenombrar = null }) { Text("Cancelar") }
            }
        )
    }

    aEliminar?.let { cot ->
        AlertDialog(
            onDismissRequest = { aEliminar = null },
            title = { Text("¿Eliminar cotización?") },
            text = { Text("Se borrará del dispositivo. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.eliminar(cot)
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
private fun CotizacionThumb(
    cot: CotizacionImagenEntity,
    modifier: Modifier = Modifier,
    onAbrir: () -> Unit
) {
    val bitmap by cargarBitmap(cot.path)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onAbrir),
        contentAlignment = Alignment.BottomCenter
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = cot.titulo.ifBlank { "Cotización" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Si la imagen vino de Firestore pero el archivo se perdió, aviso.
            val perdida = cot.path.isBlank() && cot.driveFileId == null
            Text(
                if (perdida) "Imagen\nperdida" else "Sin\nvista previa",
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (cot.titulo.isNotBlank()) {
            Text(
                cot.titulo,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun VisorCotizacion(
    cot: CotizacionImagenEntity,
    onCerrar: () -> Unit,
    onCompartir: () -> Unit,
    onRenombrar: () -> Unit,
    onEliminar: () -> Unit
) {
    val bitmap by cargarBitmap(cot.path)
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(cot.titulo.ifBlank { "Cotización" }) },
        text = {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(360.dp)
                )
            } else {
                Text("No se pudo cargar la imagen.")
            }
        },
        confirmButton = {
            Button(onClick = onCompartir) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text("Compartir")
            }
        },
        dismissButton = {
            Column {
                TextButton(onClick = onRenombrar) { Text("Renombrar") }
                TextButton(onClick = onEliminar) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("Eliminar")
                }
                TextButton(onClick = onCerrar) { Text("Cerrar") }
            }
        }
    )
}

/**
 * Comparte la imagen usando FileProvider para que apps externas (WhatsApp,
 * Gmail, etc.) puedan leer el archivo de filesDir.
 */
private fun compartirImagen(context: Context, archivo: File, titulo: String) {
    if (!archivo.exists()) return
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        archivo
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        if (titulo.isNotBlank()) putExtra(Intent.EXTRA_TEXT, titulo)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir cotización"))
}

@Composable
private fun cargarBitmap(path: String?): androidx.compose.runtime.State<ImageBitmap?> {
    val state = remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        if (path.isNullOrBlank()) { state.value = null; return@LaunchedEffect }
        val archivo = File(path)
        if (!archivo.exists()) { state.value = null; return@LaunchedEffect }
        val opciones = BitmapFactory.Options().apply { inSampleSize = 2 }
        state.value = runCatching {
            BitmapFactory.decodeFile(archivo.absolutePath, opciones)?.asImageBitmap()
        }.getOrNull()
    }
    return state
}
