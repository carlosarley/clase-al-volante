package com.carlostamayo.clasealvolante.ui.camara

import androidx.compose.foundation.layout.safeDrawingPadding
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Pantalla obligatoria para cerrar una sesión como TOMADA: el instructor debe
 * tomar una foto del alumno. La foto se guarda en almacenamiento interno
 * (privado, sin permisos de almacenamiento) y se devuelve su ruta local.
 */
@Composable
fun CameraCaptureScreen(
    sesionId: Long,
    onEvidenciaConfirmada: (rutaLocal: String) -> Unit,
    onCancelar: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var tienePermiso by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido -> tienePermiso = concedido }

    LaunchedEffect(Unit) {
        if (!tienePermiso) launcher.launch(Manifest.permission.CAMERA)
    }

    if (!tienePermiso) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Se requiere permiso de cámara para registrar la evidencia.")
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                Text("Conceder permiso")
            }
            TextButton(onClick = onCancelar) { Text("Volver") }
        }
        return
    }

    val imageCapture = remember { ImageCapture.Builder().build() }
    // El instructor parte siempre con cámara frontal (la usa para encuadrar al
    // alumno) pero puede cambiar a la trasera con el botón de la esquina.
    var usandoFrontal by remember { mutableStateOf(true) }
    val selector = if (usandoFrontal) CameraSelector.DEFAULT_FRONT_CAMERA
        else CameraSelector.DEFAULT_BACK_CAMERA
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(selector) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            } catch (e: Exception) {
                Log.e("CameraX", "Error al vincular la cámara", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { previewView }
        )

        FilledTonalIconButton(
            onClick = { usandoFrontal = !usandoFrontal },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(16.dp)
        ) {
            Icon(
                Icons.Rounded.Cameraswitch,
                contentDescription = "Cambiar cámara"
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = {
                tomarFoto(context, imageCapture, sesionId, onEvidenciaConfirmada)
            }) { Text("Tomar evidencia y finalizar clase") }
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    }
}

/** Guarda la foto en almacenamiento interno y devuelve la ruta absoluta. */
private fun tomarFoto(
    context: Context,
    imageCapture: ImageCapture,
    sesionId: Long,
    onGuardada: (String) -> Unit
) {
    val archivo = File(
        context.filesDir,
        "evidencia_sesion_${sesionId}_${System.currentTimeMillis()}.jpg"
    )
    val opciones = ImageCapture.OutputFileOptions.Builder(archivo).build()

    imageCapture.takePicture(
        opciones,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                onGuardada(archivo.absolutePath)
            }

            override fun onError(exc: ImageCaptureException) {
                Log.e("CameraX", "Error al capturar la foto", exc)
            }
        }
    )
}
