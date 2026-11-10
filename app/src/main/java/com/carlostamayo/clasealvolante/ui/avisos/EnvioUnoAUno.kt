package com.carlostamayo.clasealvolante.ui.avisos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity

/**
 * A quién ya se le abrió WhatsApp en un envío uno por uno. Un alumno queda
 * marcado al VOLVER a la app después de abrir su chat: la app no puede saber
 * si le diste enviar, por eso se puede desmarcar.
 */
@Stable
class EnvioUnoAUno(inicial: List<Long>) {
    var enviados by mutableStateOf(inicial)
        private set
    private var enVuelo: Long? = null

    fun abriendo(alumnoId: Long) { enVuelo = alumnoId }
    fun desmarcar(alumnoId: Long) { enviados = enviados - alumnoId }

    internal fun alVolver() {
        val id = enVuelo ?: return
        if (id !in enviados) enviados = enviados + id
        enVuelo = null
    }

    fun pendientes(de: List<AlumnoEntity>): List<AlumnoEntity> = de.filterNot { it.id in enviados }
}

@Composable
fun rememberEnvioUnoAUno(): EnvioUnoAUno {
    val envio = rememberSaveable(
        saver = listSaver(save = { it.enviados }, restore = { EnvioUnoAUno(it) })
    ) { EnvioUnoAUno(emptyList()) }
    val dueño = LocalLifecycleOwner.current
    DisposableEffect(dueño, envio) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) envio.alVolver()
        }
        dueño.lifecycle.addObserver(observador)
        onDispose { dueño.lifecycle.removeObserver(observador) }
    }
    return envio
}

@Composable
internal fun DestinatarioCard(
    alumno: AlumnoEntity,
    yaEnviado: Boolean,
    habilitado: Boolean,
    onEnviar: () -> Unit,
    onDesmarcar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (yaEnviado) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(alumno.nombre, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    alumno.telefono,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (yaEnviado) {
                Icon(Icons.Rounded.Check, contentDescription = "Ya avisado", tint = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onDesmarcar) { Text("Desmarcar") }
            } else {
                IconButton(onClick = onEnviar, enabled = habilitado) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar por WhatsApp")
                }
            }
        }
    }
}
