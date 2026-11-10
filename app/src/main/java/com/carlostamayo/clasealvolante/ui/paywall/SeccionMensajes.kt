package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.data.notifications.PreferenciasNotificacion
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes
import com.carlostamayo.clasealvolante.data.preferencias.TipoMensaje
import com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository
import kotlinx.coroutines.launch

/**
 * Todos los textos que se le mandan al alumno, en un solo lugar: cada uno se
 * puede editar y también apagar, para quien prefiera escribir con sus palabras.
 */
@Composable
internal fun SeccionMensajes(container: AppContainer, textoInvitacion: String) {
    val notif = container.preferenciasNotificacion
    val mensajes = container.preferenciasMensajes
    val scope = rememberCoroutineScope()

    val avisoActivo by notif.avisoActivo.collectAsState()
    val plantillaAviso by notif.plantillaAviso.collectAsState()
    val reprogramar: () -> Unit = {
        scope.launch { container.sesionRepository.reprogramarRecordatoriosPendientes() }
    }

    TarjetaSeccion(
        titulo = "Mensajes a tus alumnos",
        descripcion = "Los textos que la app deja escritos en WhatsApp. Apaga los que " +
            "no quieras mandar: el chat se abre vacío (o solo con el link)."
    ) {
        Spacer(Modifier.height(12.dp))
        EditorMensaje(
            titulo = "Aviso antes de la clase",
            descripcion = "Llega en la notificación y en \"Avisos de hoy\".",
            comodines = "{alumno}, {hora}, {listo} y {minutos}",
            activo = avisoActivo,
            onActivo = {
                notif.guardarAvisoActivo(it)
                reprogramar()
            },
            textoGuardado = plantillaAviso,
            textoPorDefecto = PreferenciasNotificacion.PLANTILLA_AVISO_POR_DEFECTO,
            guardar = {
                notif.guardarPlantillaAviso(it)
                reprogramar()
                true
            }
        )
        SeparadorSeccion()
        EditorLocal(
            mensajes, TipoMensaje.RECORDATORIO,
            titulo = "Recordar clase",
            descripcion = "El botón \"Recordar clase\" de cada clase en el calendario.",
            comodines = "{alumno}, {dia}, {hora}, {duracion} y {vehiculo}"
        )
        SeparadorSeccion()
        EditorLocal(
            mensajes, TipoMensaje.LINK_AGENDA,
            titulo = "Link de agenda",
            descripcion = "Acompaña el link personal para que el alumno aparte su " +
                "clase. El link va siempre al final.",
            comodines = "{alumno}"
        )
        SeparadorSeccion()
        EditorLocal(
            mensajes, TipoMensaje.RESENA,
            titulo = "Pedir reseña",
            descripcion = "Se ofrece cuando un alumno termina todas las clases de su " +
                "paquete, y desde su ficha.",
            comodines = "{alumno}, {enlace_resena} y {redes}"
        )
        if (mensajes.activo(TipoMensaje.RESENA).collectAsState().value) {
            Spacer(Modifier.height(16.dp))
            DatosResena(mensajes)
        }
        SeparadorSeccion()
        EditorLocal(
            mensajes, TipoMensaje.CONFIRMACION,
            titulo = "Clase programada",
            descripcion = "Se abre en WhatsApp después de agendar una clase a mano " +
                "en el calendario, para avisarle al alumno.",
            comodines = "{alumno}, {dia}, {hora}, {duracion} y {vehiculo}"
        )
        SeparadorSeccion()
        EditorLocal(
            mensajes, TipoMensaje.CANCELACION,
            titulo = "Clase cancelada",
            descripcion = "Se abre en WhatsApp después de cancelar una clase, desde el " +
                "calendario o al aceptar la petición del alumno.",
            comodines = "{alumno}, {dia}, {hora} y {vehiculo}"
        )
        SeparadorSeccion()
        val invitacionActiva by mensajes.activo(TipoMensaje.INVITACION).collectAsState()
        EditorMensaje(
            titulo = "Invitación a inscribirse",
            descripcion = "Con el link del formulario para un alumno nuevo. El link va " +
                "siempre al final.",
            comodines = null,
            activo = invitacionActiva,
            onActivo = { mensajes.guardarActivo(TipoMensaje.INVITACION, it) },
            textoGuardado = textoInvitacion,
            textoPorDefecto = ConfiguracionRepository.MENSAJE_INVITACION_POR_DEFECTO,
            guardar = container.configuracionRepository::guardarMensajeInvitacion
        )
    }
}

/**
 * Enlace de reseñas y redes del instructor, aparte del texto: así nadie tiene
 * que pegar sus enlaces dentro del mensaje (y no se borran sin querer al
 * editarlo). Si quedan vacíos, esa parte no sale.
 */
@Composable
private fun DatosResena(mensajes: PreferenciasMensajes) {
    val enlaceGuardado by mensajes.enlaceResena.collectAsState()
    val redesGuardadas by mensajes.redes.collectAsState()
    var enlace by remember(enlaceGuardado) { mutableStateOf(enlaceGuardado) }
    var redes by remember(redesGuardadas) { mutableStateOf(redesGuardadas) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val enlaceValido = enlace.isBlank() || enlace.trim().let {
        it.startsWith("https://") || it.startsWith("http://")
    }
    val cambio = enlace.trim() != enlaceGuardado || redes.trim() != redesGuardadas

    OutlinedTextField(
        value = enlace,
        onValueChange = {
            enlace = it
            aviso = null
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = !enlaceValido,
        label = { Text("Enlace de reseñas") },
        placeholder = { Text("https://g.page/r/…/review") },
        supportingText = {
            Text(
                if (enlaceValido) "Tu enlace de Google, Facebook, etc. Va en {enlace_resena}."
                else "Debe empezar por https://"
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = redes,
        onValueChange = {
            redes = it
            aviso = null
        },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
        label = { Text("Redes sociales") },
        placeholder = { Text("Instagram: https://instagram.com/…\nTikTok: https://tiktok.com/@…") },
        supportingText = { Text("Una por línea. Van en {redes}.") }
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = {
            mensajes.guardarDatosResena(enlace, redes)
            aviso = "Enlaces guardados."
        },
        enabled = cambio && enlaceValido,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Guardar enlaces", maxLines = 1) }
    aviso?.let {
        Spacer(Modifier.height(8.dp))
        TextoAyuda(it)
    }
}

/** Editor de un mensaje que se guarda en el teléfono ([PreferenciasMensajes]). */
@Composable
private fun EditorLocal(
    mensajes: PreferenciasMensajes,
    tipo: TipoMensaje,
    titulo: String,
    descripcion: String,
    comodines: String
) {
    val activo by mensajes.activo(tipo).collectAsState()
    val plantilla by mensajes.plantilla(tipo).collectAsState()
    EditorMensaje(
        titulo = titulo,
        descripcion = descripcion,
        comodines = comodines,
        activo = activo,
        onActivo = { mensajes.guardarActivo(tipo, it) },
        textoGuardado = plantilla,
        textoPorDefecto = PreferenciasMensajes.porDefecto(tipo),
        guardar = {
            mensajes.guardarPlantilla(tipo, it)
            true
        }
    )
}

/**
 * Un mensaje: interruptor para mandarlo o no y, si está prendido, su texto en
 * un borrador que solo se guarda al tocar "Guardar".
 */
@Composable
private fun EditorMensaje(
    titulo: String,
    descripcion: String,
    comodines: String?,
    activo: Boolean,
    onActivo: (Boolean) -> Unit,
    textoGuardado: String,
    textoPorDefecto: String,
    guardar: suspend (String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var borrador by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val texto = borrador ?: textoGuardado
    val cambio = borrador != null && borrador?.trim() != textoGuardado.trim()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.SemiBold)
            TextoAyuda(descripcion)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = activo, onCheckedChange = onActivo)
    }
    if (!activo) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Apagado: no se manda este texto.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        return
    }
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = texto,
        onValueChange = {
            borrador = it
            aviso = null
        },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
        label = { Text("Texto") }
    )
    comodines?.let {
        Spacer(Modifier.height(4.dp))
        TextoAyuda("Puedes usar $it: se reemplazan por los datos de cada alumno.")
    }
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                borrador = textoPorDefecto
                aviso = null
            },
            enabled = !guardando,
            modifier = Modifier.weight(1f)
        ) { Text("Restaurar", maxLines = 1) }
        Button(
            onClick = {
                val nuevo = borrador?.trim().orEmpty()
                if (nuevo.isEmpty()) {
                    aviso = "El texto no puede estar vacío."
                    return@Button
                }
                guardando = true
                scope.launch {
                    val ok = guardar(nuevo)
                    guardando = false
                    aviso = if (ok) {
                        borrador = null
                        "Mensaje guardado."
                    } else {
                        "No se pudo guardar. Revisa tu conexión."
                    }
                }
            },
            enabled = cambio && !guardando,
            modifier = Modifier.weight(1f)
        ) { Text(if (guardando) "Guardando…" else "Guardar", maxLines = 1) }
    }
    aviso?.let {
        Spacer(Modifier.height(8.dp))
        TextoAyuda(it)
    }
}
