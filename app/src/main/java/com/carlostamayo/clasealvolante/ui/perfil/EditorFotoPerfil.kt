package com.carlostamayo.clasealvolante.ui.perfil

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.TextButton
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPerfil
import com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil
import com.carlostamayo.clasealvolante.ui.common.SelectorCapsula
import com.carlostamayo.clasealvolante.util.recortarFotoPerfil
import kotlinx.coroutines.launch
import java.io.File

/**
 * Cámara del sistema pidiendo la cámara frontal. Los extras no son oficiales,
 * pero los respetan la mayoría de cámaras; si alguna los ignora, abre la de
 * atrás y la persona la voltea.
 */
private class TomarSelfie : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).apply {
            putExtra("android.intent.extras.CAMERA_FACING", 1)
            putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
            putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
        }
}

/**
 * Hoja para cambiar la foto de perfil: tomarse una selfie o subir una foto
 * (a las dos se les quita el fondo), elegir un avatar ilustrado o quedarse
 * con la inicial, y el color del círculo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorFotoPerfil(prefs: PreferenciasPerfil, inicial: String, onCerrar: () -> Unit) {
    val foto by prefs.foto.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var procesando by remember { mutableStateOf(false) }
    // Avatar, inicial y color se eligen en borrador y se aplican con "Guardar".
    // Una selfie o foto nueva sí se guarda al momento (ya quedó procesada) y
    // reinicia el borrador.
    var borrador by remember(foto.version) { mutableStateOf(foto) }

    // Selfie y galería terminan igual: se quita el fondo y queda sobre el color.
    val usarFoto: (Uri) -> Unit = { uri ->
        procesando = true
        scope.launch {
            runCatching { recortarFotoPerfil(context, uri, prefs.archivoFoto) }
                .onSuccess { sinFondo ->
                    prefs.fotoGuardada(conFondo = !sinFondo)
                    if (!sinFondo) {
                        Toast.makeText(
                            context,
                            "No pudimos quitar el fondo, así que le pusimos tu color encima.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                .onFailure {
                    Toast.makeText(context, "No se pudo usar esa imagen. Prueba con otra.", Toast.LENGTH_LONG).show()
                }
            procesando = false
        }
    }

    // Selector de fotos del sistema: no pide permisos.
    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(usarFoto)
    }

    // La selfie se guarda en un archivo propio y se comparte con la cámara por el FileProvider.
    val archivoSelfie = remember { File(context.filesDir, "perfil/selfie.jpg") }
    val uriSelfie = remember {
        archivoSelfie.parentFile?.mkdirs()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivoSelfie)
    }
    val tomarSelfie = rememberLauncherForActivityResult(TomarSelfie()) { tomada ->
        if (tomada) usarFoto(uriSelfie)
    }
    // Como la app declara el permiso de cámara (por la evidencia), Android exige
    // tenerlo concedido también para abrir la cámara del sistema.
    val pedirCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) tomarSelfie.launch(uriSelfie)
        else Toast.makeText(context, "Sin permiso de cámara no se puede tomar la selfie.", Toast.LENGTH_LONG).show()
    }

    // Abre completa: a media altura los avatares quedaban escondidos abajo.
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        ContenidoEditorFoto(
            foto = borrador,
            inicial = inicial,
            archivoFoto = prefs.archivoFoto,
            procesando = procesando,
            onTomarSelfie = {
                val tiene = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (tiene) tomarSelfie.launch(uriSelfie) else pedirCamara.launch(Manifest.permission.CAMERA)
            },
            onSubirFoto = {
                elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onInicial = { borrador = borrador.copy(tipo = TipoFotoPerfil.INICIAL) },
            onAvatar = { borrador = borrador.copy(tipo = TipoFotoPerfil.AVATAR, avatar = it) },
            onColor = { borrador = borrador.copy(color = it) },
            mostrarExclusivos = LicenciaVitalicia.tiene(),
            hayCambios = borrador != foto,
            onGuardar = {
                when (borrador.tipo) {
                    TipoFotoPerfil.AVATAR -> borrador.avatar?.let(prefs::elegirAvatar)
                    TipoFotoPerfil.INICIAL -> prefs.usarInicial()
                    TipoFotoPerfil.FOTO -> Unit
                }
                if (borrador.color != foto.color) prefs.elegirColor(borrador.color)
                onCerrar()
            }
        )
    }
}

/** El contenido de la hoja, sin estado propio (se dibuja también en las capturas). */
@Composable
internal fun ContenidoEditorFoto(
    foto: FotoPerfil,
    inicial: String,
    archivoFoto: File?,
    procesando: Boolean,
    onTomarSelfie: () -> Unit,
    onSubirFoto: () -> Unit,
    onInicial: () -> Unit,
    onAvatar: (String) -> Unit,
    onColor: (Int) -> Unit,
    /** Avatares personales, solo para la cuenta del desarrollador. */
    mostrarExclusivos: Boolean = false,
    /** Si hay algo elegido que todavía no se guardó. */
    hayCambios: Boolean = false,
    onGuardar: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // "Guardar" arriba, al lado del título: se ve apenas se elige un avatar.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Tu foto de perfil",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onGuardar, enabled = hayCambios) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Guardar")
            }
        }
        Spacer(Modifier.height(12.dp))
        AvatarPerfil(foto, inicial, 104.dp, archivoFoto = archivoFoto, exclusivosPermitidos = mostrarExclusivos)

        // Los avatares van primero y por grupos: así se ven todos sin bajar.
        Titulo("Elige tu avatar")
        val grupos = buildList {
            add(GrupoAvatares.PERSONAS)
            add(GrupoAvatares.ANIMALES)
            if (mostrarExclusivos) add(GrupoAvatares.EXCLUSIVOS)
        }
        var grupo by remember {
            mutableStateOf(
                if (AvataresAnimales.any { it.first == foto.avatar }) GrupoAvatares.ANIMALES else GrupoAvatares.PERSONAS
            )
        }
        SelectorCapsula(
            opciones = grupos,
            elegida = grupo,
            onElegir = { grupo = it },
            texto = { it.titulo }
        )
        Spacer(Modifier.height(8.dp))
        GrillaAvatares(
            when (grupo) {
                GrupoAvatares.PERSONAS -> AvataresPersonas
                GrupoAvatares.ANIMALES -> AvataresAnimales
                GrupoAvatares.EXCLUSIVOS -> AvataresExclusivos
            },
            foto, inicial, onAvatar,
            exclusivos = grupo == GrupoAvatares.EXCLUSIVOS
        )

        Titulo("O usa una foto tuya")
        if (procesando) {
            Text("Quitando el fondo…", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(Modifier.width(160.dp))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onTomarSelfie) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tomar selfie")
                }
                OutlinedButton(onClick = onSubirFoto) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Galería")
                }
            }
            TextButton(onClick = onInicial) { Text("Usar mi inicial") }
        }
        Text(
            "A la selfie o foto le quitamos el fondo y la ponemos sobre tu color.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        Titulo("Color de fondo")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ColoresPerfil.forEachIndexed { i, color ->
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable { onColor(i) },
                    contentAlignment = Alignment.Center
                ) {
                    if (foto.color == i) {
                        Icon(Icons.Rounded.Check, contentDescription = "Elegido", tint = Color.White)
                    }
                }
            }
        }
    }
}

private enum class GrupoAvatares(val titulo: String) {
    PERSONAS("Personas"), ANIMALES("Animales"), EXCLUSIVOS("Solo para ti")
}

private const val AVATARES_POR_FILA = 4

/** Avatares en filas de a cuatro, sobre el color elegido; el actual lleva un aro. */
@Composable
private fun GrillaAvatares(
    avatares: List<Pair<String, Int>>,
    foto: FotoPerfil,
    inicial: String,
    onAvatar: (String) -> Unit,
    exclusivos: Boolean = false
) {
    avatares.chunked(AVATARES_POR_FILA).forEach { fila ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            fila.forEach { (nombre, _) ->
                val elegido = foto.tipo == TipoFotoPerfil.AVATAR && foto.avatar == nombre
                // Aro separado por un espacio: se ve aunque sea del mismo color del fondo.
                Box(
                    Modifier
                        .border(
                            width = 3.dp,
                            color = if (elegido) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape
                        )
                        .padding(5.dp)
                        .clip(CircleShape)
                        .clickable { onAvatar(nombre) }
                ) {
                    AvatarPerfil(
                        foto.copy(tipo = TipoFotoPerfil.AVATAR, avatar = nombre), inicial, 62.dp,
                        exclusivosPermitidos = exclusivos
                    )
                }
            }
            // Huecos para que la última fila quede alineada con las de arriba.
            repeat(AVATARES_POR_FILA - fila.size) { Spacer(Modifier.size(72.dp)) }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp)
    )
}
