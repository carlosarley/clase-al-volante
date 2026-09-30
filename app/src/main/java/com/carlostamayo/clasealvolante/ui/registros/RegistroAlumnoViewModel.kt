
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
