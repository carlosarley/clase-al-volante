package com.carlostamayo.clasealvolante.ui.contacto

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.util.AccionesContacto

/**
 * Puente entre los botones de contacto (WhatsApp / mapas) de las pantallas y las
 * acciones de [AccionesContacto]. Decide si abrir directo o preguntar con cuál
 * app, respetando la preferencia guardada. Cuando hay que preguntar, expone el
 * estado para que [ContactoDialogs] muestre un diálogo bonito con opción de
 * "recordar mi decisión".
 *
 * Se crea una vez por pantalla con [rememberContactoLauncher] y se acompaña de
 * un `ContactoDialogs(launcher)` en el árbol de la pantalla.
 */
data class PendienteWhatsApp(
    val telefono: String,
    val mensaje: String,
    val instalados: List<String>
)

data class PendienteMapas(
    val direccion: String,
    val instalados: List<String>
)

/**
 * Puente entre los botones de contacto (WhatsApp / mapas) de las pantallas y las
 * acciones de [AccionesContacto]. Decide si abrir directo o preguntar con cuál
 * app, respetando la preferencia guardada. Cuando hay que preguntar, expone el
 * estado para que [ContactoDialogs] muestre un diálogo bonito con opción de
 * "recordar mi decisión".
 *
 * Se crea una vez por pantalla con [rememberContactoLauncher] y se acompaña de
 * un `ContactoDialogs(launcher)` en el árbol de la pantalla.
 */
class ContactoLauncher(
    private val context: Context,
    private val prefs: PreferenciasContacto,
    /**
     * Ciudad en la que trabaja el instructor. Se le agrega a la dirección al
     * navegar: sin ciudad, "Calle 45 #23-12" le sirve a Waze en cualquier
     * parte del país y manda al instructor a otro lado.
     */
    private val ciudad: String = ""
) {
    var solicitudWhatsApp by mutableStateOf<PendienteWhatsApp?>(null)
        private set
    var solicitudMapas by mutableStateOf<PendienteMapas?>(null)
        private set

    /** Abre WhatsApp: directo si hay una sola app o hay preferencia; si no, pregunta. */
    fun whatsApp(telefono: String, mensaje: String = "") {
        val instalados = AccionesContacto.whatsAppInstalados(this.context)
        if (instalados.size < 2) {
            AccionesContacto.lanzarWhatsApp(this.context, telefono, mensaje, instalados.firstOrNull())
            return
        }
        val pref = prefs.appWhatsApp.value
        if ((pref != PreferenciasContacto.PREGUNTAR) && instalados.contains(pref)) {
            AccionesContacto.lanzarWhatsApp(this.context, telefono, mensaje, pref)
        } else {
            solicitudWhatsApp = PendienteWhatsApp(telefono, mensaje, instalados)
        }
    }

    /** Abre la dirección en mapas: directo si hay una sola app o preferencia; si no, pregunta. */
    fun mapas(direccion: String) {
        val instalados = AccionesContacto.mapasInstalados(this.context)
        if (instalados.size < 2) {
            AccionesContacto.lanzarMapas(
                this.context, direccion, instalados.firstOrNull(), ciudad
            )
            return
        }
        val pref = prefs.appMapas.value
        if ((pref != PreferenciasContacto.PREGUNTAR) && instalados.contains(pref)) {
            AccionesContacto.lanzarMapas(this.context, direccion, pref, ciudad)
        } else {
            solicitudMapas = PendienteMapas(direccion, instalados)
        }
    }

    /**
     * Abre WhatsApp en "Enviar a…" para mandarle [mensaje] a un grupo. Usa la
     * app que el instructor eligió antes; si no eligió, la normal.
     */
    fun compartirEnGrupo(mensaje: String) {
        val instalados = AccionesContacto.whatsAppInstalados(this.context)
        val pref = prefs.appWhatsApp.value
        val paquete = if (instalados.contains(pref)) pref else instalados.firstOrNull()
        AccionesContacto.compartirEnWhatsApp(this.context, mensaje, paquete)
    }

    fun confirmarWhatsApp(paquete: String, recordar: Boolean) {
        val s = solicitudWhatsApp ?: return
        if (recordar) prefs.guardarAppWhatsApp(paquete)
        AccionesContacto.lanzarWhatsApp(this.context, s.telefono, s.mensaje, paquete)
        solicitudWhatsApp = null
    }

    fun confirmarMapas(paquete: String, recordar: Boolean) {
        val s = solicitudMapas ?: return
        if (recordar) prefs.guardarAppMapas(paquete)
        AccionesContacto.lanzarMapas(this.context, s.direccion, paquete, ciudad)
        solicitudMapas = null
    }

    fun cancelarWhatsApp() { solicitudWhatsApp = null }
    fun cancelarMapas() { solicitudMapas = null }
}

@Composable
fun rememberContactoLauncher(
    prefs: PreferenciasContacto,
    ciudad: String = ""
): ContactoLauncher {
    val context = LocalContext.current
    return remember(prefs, ciudad) { ContactoLauncher(context, prefs, ciudad) }
}

/**
 * Muestra el diálogo de selección de app cuando el [launcher] lo pide. Colócalo
 * una vez en el árbol de la pantalla (p.ej. justo dentro del Scaffold).
 */
@Composable
fun ContactoDialogs(launcher: ContactoLauncher) {
    launcher.solicitudWhatsApp?.let { s ->
        SelectorAppDialog(
            titulo = "¿Con cuál WhatsApp?",
            subtitulo = "Tienes WhatsApp y WhatsApp Business. Elige con cuál escribirle.",
            opciones = s.instalados,
            onSeleccionar = { paquete, recordar -> launcher.confirmarWhatsApp(paquete, recordar) },
            onCancelar = { launcher.cancelarWhatsApp() }
        )
    }
    launcher.solicitudMapas?.let { s ->
        SelectorAppDialog(
            titulo = "¿Con cuál abrir la dirección?",
            subtitulo = "Tienes Waze y Google Maps. Elige tu app de navegación.",
            opciones = s.instalados,
            onSeleccionar = { paquete, recordar -> launcher.confirmarMapas(paquete, recordar) },
            onCancelar = { launcher.cancelarMapas() }
        )
    }
}

@Composable
private fun SelectorAppDialog(
    titulo: String,
    subtitulo: String,
    opciones: List<String>,
    onSeleccionar: (paquete: String, recordar: Boolean) -> Unit,
    onCancelar: () -> Unit
) {
    var recordar by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            Column {
                Text(
                    subtitulo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                opciones.forEach { paquete ->
                    OpcionApp(
                        paquete = paquete,
                        onClick = { onSeleccionar(paquete, recordar) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { recordar = !recordar },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = recordar, onCheckedChange = { recordar = it })
                    Text(
                        "Recordar mi decisión",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        // Sin botón de confirmar: se elige tocando una app. Solo dejamos cancelar.
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

@Composable
private fun OpcionApp(paquete: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = iconoDe(paquete),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(0.dp))
            Text(
                text = PreferenciasContacto.etiqueta(paquete),
                modifier = Modifier.padding(start = 14.dp),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun iconoDe(paquete: String): ImageVector = when (paquete) {
    AccionesContacto.PAQUETE_WAZE -> Icons.Rounded.Navigation
    AccionesContacto.PAQUETE_MAPS -> Icons.Rounded.Map
    else -> Icons.AutoMirrored.Rounded.Message
}
