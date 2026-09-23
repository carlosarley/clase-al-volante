package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.util.AccionesContacto
import kotlinx.coroutines.launch

/** Tarjeta con título que agrupa cada bloque de ajustes de "Mi cuenta". */
@Composable
internal fun TarjetaSeccion(
    titulo: String,
    descripcion: String? = null,
    colorTitulo: Color = Color.Unspecified,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorTitulo
            )
            descripcion?.let {
                Spacer(Modifier.height(4.dp))
                TextoAyuda(it)
            }
            contenido()
        }
    }
}

/** Texto gris pequeño que explica un ajuste. */
@Composable
internal fun TextoAyuda(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Separador con aire entre subsecciones de una misma tarjeta. */
@Composable
internal fun SeparadorSeccion() {
    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
    Spacer(Modifier.height(16.dp))
}

/** Fila de chips para escoger una opción de una lista corta. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> SelectorChips(
    opciones: List<Pair<T, String>>,
    seleccion: T,
    onElegir: (T) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opciones.forEach { (valor, etiqueta) ->
            FilterChip(
                selected = valor == seleccion,
                onClick = { if (valor != seleccion) onElegir(valor) },
                label = { Text(etiqueta) }
            )
        }
    }
}

/** Qué app abrir para WhatsApp y para navegar a la dirección del alumno. */
@Composable
internal fun SeccionContacto(preferencias: PreferenciasContacto) {
    val appWhatsApp by preferencias.appWhatsApp.collectAsState()
    val appMapas by preferencias.appMapas.collectAsState()

    TarjetaSeccion(
        titulo = "Contacto y navegación",
        descripcion = "Cuando tienes dos apps instaladas, elige con cuál abrir " +
            "o deja que la app te pregunte cada vez."
    ) {
        Spacer(Modifier.height(12.dp))
        Text("WhatsApp", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        SelectorChips(OPCIONES_WHATSAPP, appWhatsApp, preferencias::guardarAppWhatsApp)

        SeparadorSeccion()
        Text("Mapas y navegación", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        SelectorChips(OPCIONES_MAPAS, appMapas, preferencias::guardarAppMapas)
    }
}

/**
 * Texto que se guarda en la nube y el alumno ve (términos, mensaje de
 * invitación). Se edita en un borrador local y solo se sube al dar "Guardar".
 */
@Composable
internal fun SeccionTextoEditable(
    titulo: String,
    descripcion: String,
    etiqueta: String,
    textoGuardado: String,
    textoPorDefecto: String,
    lineasMinimas: Int,
    avisoVacio: String,
    avisoGuardado: String,
    guardar: suspend (String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var borrador by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val cambio = borrador != null && borrador?.trim() != textoGuardado.trim()

    TarjetaSeccion(titulo = titulo, descripcion = descripcion) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = borrador ?: textoGuardado,
            onValueChange = {
                borrador = it
                aviso = null
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = lineasMinimas,
            label = { Text(etiqueta) }
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = !guardando,
                onClick = {
                    borrador = textoPorDefecto
                    aviso = null
                }
            ) { Text("Restaurar texto") }
            Button(
                modifier = Modifier.weight(1f),
                enabled = cambio && !guardando,
                onClick = {
                    val nuevo = borrador?.trim().orEmpty()
                    if (nuevo.isEmpty()) {
                        aviso = avisoVacio
                        return@Button
                    }
                    guardando = true
                    aviso = null
                    scope.launch {
                        val ok = guardar(nuevo)
                        guardando = false
                        aviso = if (ok) {
                            borrador = null
                            avisoGuardado
                        } else {
                            "No se pudo guardar. Revisa tu conexión."
                        }
                    }
                }
            ) {
                Text(if (guardando) "Guardando…" else "Guardar")
            }
        }
        aviso?.let {
            Spacer(Modifier.height(8.dp))
            TextoAyuda(it)
        }
    }
}

/**
 * Diálogo con [TimePicker] para elegir una hora. Confirma solo cuando el
 * usuario aprieta "Guardar" (no vale con arrastrar la manecilla).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HoraDialog(
    titulo: String,
    horaInicial: Int,
    minutoInicial: Int,
    onConfirmar: (Int, Int) -> Unit,
    onCancelar: () -> Unit
) {
    val estado = rememberTimePickerState(
        initialHour = horaInicial,
        initialMinute = minutoInicial,
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = { TimePicker(state = estado) },
        confirmButton = {
            Button(onClick = { onConfirmar(estado.hour, estado.minute) }) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

/** Formatea "H:mm a" (ej. 9:00 PM). */
internal fun formatoHora12(hora24: Int, minuto: Int): String {
    val h12 = when {
        hora24 == 0 -> 12
        hora24 > 12 -> hora24 - 12
        else -> hora24
    }
    val sufijo = if (hora24 < 12) "AM" else "PM"
    val mm = minuto.toString().padStart(2, '0')
    return "$h12:$mm $sufijo"
}

/** Opciones (valor guardado → etiqueta) para la preferencia de WhatsApp. */
private val OPCIONES_WHATSAPP: List<Pair<String, String>> = listOf(
    PreferenciasContacto.PREGUNTAR to "Preguntar",
    AccionesContacto.PAQUETE_WHATSAPP to "WhatsApp",
    AccionesContacto.PAQUETE_WHATSAPP_BUSINESS to "WhatsApp Business"
)

/** Opciones (valor guardado → etiqueta) para la preferencia de mapas. */
private val OPCIONES_MAPAS: List<Pair<String, String>> = listOf(
    PreferenciasContacto.PREGUNTAR to "Preguntar",
    AccionesContacto.PAQUETE_WAZE to "Waze",
    AccionesContacto.PAQUETE_MAPS to "Google Maps"
)
