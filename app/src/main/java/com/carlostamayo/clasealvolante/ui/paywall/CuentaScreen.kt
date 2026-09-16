package com.carlostamayo.clasealvolante.ui.paywall

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.FilterChip
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.data.billing.BillingIds
import com.carlostamayo.clasealvolante.data.billing.LicenseState
import com.carlostamayo.clasealvolante.data.notifications.PreferenciasNotificacion
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository
import com.carlostamayo.clasealvolante.util.AccionesContacto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Pantalla de gestión de cuenta: muestra el estado de la suscripción, lleva al
 * usuario a Play Store para cancelar y ofrece eliminar la cuenta por completo
 * (requisito obligatorio de Google Play).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CuentaScreen(
    container: AppContainer,
    onVolver: () -> Unit,
    onIrAComoUsar: () -> Unit,
    onIrAHorario: () -> Unit = {},
    onIrAPicoYPlaca: () -> Unit = {},
    onIrAPaywall: () -> Unit = {}
) {
    val estado by container.billingManager.estado.collectAsState()
    val minutosAntes by container.preferenciasNotificacion.minutosAntes.collectAsState()
    val evidenciaHora by container.preferenciasNotificacion.evidenciaHora.collectAsState()
    val evidenciaMinuto by container.preferenciasNotificacion.evidenciaMinuto.collectAsState()
    val minutosAvisoAlumno by container.preferenciasNotificacion
        .minutosAvisoAlumno.collectAsState()
    val minutosListoAntes by container.preferenciasNotificacion
        .minutosListoAntes.collectAsState()
    val resumenHora by container.preferenciasNotificacion.resumenHora.collectAsState()
    val resumenMinuto by container.preferenciasNotificacion.resumenMinuto.collectAsState()
    val resumenActivo by container.preferenciasNotificacion.resumenActivo.collectAsState()
    var mostrarPickerResumen by remember { mutableStateOf(false) }
    // Borrador editable del mensaje al alumno: se persiste al dar "Guardar".
    var plantillaAviso by remember {
        mutableStateOf(container.preferenciasNotificacion.obtenerPlantillaAviso())
    }
    var mostrarPickerEvidencia by remember { mutableStateOf(false) }
    val appWhatsApp by container.preferenciasContacto.appWhatsApp.collectAsState()
    val appMapas by container.preferenciasContacto.appMapas.collectAsState()
    val terminosRemotos by container.configuracionRepository.observarTerminos()
        .collectAsState(initial = ConfiguracionRepository.TERMINOS_POR_DEFECTO)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmarEliminar by remember { mutableStateOf(false) }
    var eliminando by remember { mutableStateOf(false) }
    var errorEliminar by remember { mutableStateOf<String?>(null) }

    // Migra los términos ya guardados a la colección pública (por si la cuenta
    // los tenía desde antes de separar la config pública de la privada).
    androidx.compose.runtime.LaunchedEffect(Unit) {
        container.configuracionRepository.respaldarTerminosPublicos()
    }

    var terminosEditando by remember { mutableStateOf<String?>(null) }
    var guardandoTerminos by remember { mutableStateOf(false) }
    var avisoTerminos by remember { mutableStateOf<String?>(null) }
    val terminosTexto = terminosEditando ?: terminosRemotos
    val terminosCambiaron = terminosEditando != null &&
        terminosEditando?.trim() != terminosRemotos.trim()

    val mensajeRemoto by container.configuracionRepository.observarMensajeInvitacion()
        .collectAsState(initial = ConfiguracionRepository.MENSAJE_INVITACION_POR_DEFECTO)
    var mensajeEditando by remember { mutableStateOf<String?>(null) }
    var guardandoMensaje by remember { mutableStateOf(false) }
    var avisoMensaje by remember { mutableStateOf<String?>(null) }
    val mensajeTexto = mensajeEditando ?: mensajeRemoto
    val mensajeCambio = mensajeEditando != null &&
        mensajeEditando?.trim() != mensajeRemoto.trim()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi cuenta") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Licencia",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    val esVitalicia = com.carlostamayo.clasealvolante.data.billing
                        .LicenciaVitalicia.tiene()
                    Text(
                        if (esVitalicia)
                            "Licencia vitalicia (cuenta del desarrollador). Sin publicidad."
                        else textoEstado(estado)
                    )
                    Spacer(Modifier.height(12.dp))
                    if (estado is LicenseState.Inactiva && !esVitalicia) {
                        Button(
                            onClick = onIrAPaywall,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Quitar publicidad") }
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = { abrirGestionPlay(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Gestionar en Play Store") }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { scope.launch { container.billingManager.refrescarEstado() } }
                    ) { Text("Restaurar compra") }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Sesión",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        container.authRepository.usuarioActual()?.email ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { scope.launch { container.authRepository.logout() } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Cerrar sesión") }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Notificaciones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "¿Cuánto antes quieres recibir el recordatorio de cada clase?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreferenciasNotificacion.OPCIONES_MINUTOS.forEach { opcion ->
                            FilterChip(
                                selected = opcion == minutosAntes,
                                onClick = {
                                    if (opcion == minutosAntes) return@FilterChip
                                    container.preferenciasNotificacion.guardarMinutosAntes(opcion)
                                    scope.launch {
                                        container.sesionRepository.reprogramarRecordatoriosPendientes()
                                    }
                                },
                                label = { Text("$opcion min") }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Actualmente: $minutosAntes minutos antes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))
                    androidx.compose.material3.HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    Text("Horarios de atención", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Las horas que declares aquí son las únicas que el " +
                            "alumno ve en tu página de reservas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onIrAHorario,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Configurar mis horarios") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onIrAPicoYPlaca,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Configurar Pico y Placa") }

                    Spacer(Modifier.height(16.dp))
                    androidx.compose.material3.HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    Text("Respaldo de tus datos", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Genera un archivo con tus alumnos, clases, pagos y " +
                            "teoría para guardarlo donde quieras. Las fotos no " +
                            "van incluidas: esas ya están en tu Drive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val ok = com.carlostamayo.clasealvolante.util
                                    .RespaldoDatos.generarYCompartir(context)
                                if (!ok) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "No se pudo generar el respaldo.",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Exportar respaldo") }

                    Spacer(Modifier.height(16.dp))
                    androidx.compose.material3.HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    Text("Aviso al alumno", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Antes de cada clase te llega una notificación con el " +
                            "mensaje ya escrito y un botón que abre WhatsApp " +
                            "con el alumno: solo le das enviar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Resumen de la mañana",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Un solo aviso con todos los alumnos del día, " +
                                    "para despacharlos de una sentada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = resumenActivo,
                            onCheckedChange = {
                                container.preferenciasNotificacion
                                    .guardarResumenActivo(it)
                                container.resumenDiario.reprogramar()
                            }
                        )
                    }
                    if (resumenActivo) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { mostrarPickerResumen = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Llega a las " + formatoHora12(resumenHora, resumenMinuto))
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        "¿Cuánto antes te lo recordamos?",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreferenciasNotificacion.OPCIONES_MINUTOS.forEach { opcion ->
                            FilterChip(
                                selected = opcion == minutosAvisoAlumno,
                                onClick = {
                                    if (opcion == minutosAvisoAlumno) return@FilterChip
                                    container.preferenciasNotificacion
                                        .guardarMinutosAvisoAlumno(opcion)
                                    scope.launch {
                                        container.sesionRepository
                                            .reprogramarRecordatoriosPendientes()
                                    }
                                },
                                label = { Text("$opcion min") }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "¿Cuánto antes debe estar listo el alumno?",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreferenciasNotificacion.OPCIONES_LISTO_ANTES.forEach { opcion ->
                            FilterChip(
                                selected = opcion == minutosListoAntes,
                                onClick = {
                                    if (opcion == minutosListoAntes) return@FilterChip
                                    container.preferenciasNotificacion
                                        .guardarMinutosListoAntes(opcion)
                                    scope.launch {
                                        // Este número también sale en la página
                                        // de reservas, así que la republicamos.
                                        container.disponibilidadRepository.publicar()
                                        container.sesionRepository
                                            .reprogramarRecordatoriosPendientes()
                                    }
                                },
                                label = { Text("$opcion min") }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = plantillaAviso,
                        onValueChange = { plantillaAviso = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        label = { Text("Mensaje para el alumno") }
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Puedes usar {alumno}, {hora}, {listo} y {minutos}: se " +
                            "reemplazan por los datos de cada clase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                container.preferenciasNotificacion
                                    .guardarPlantillaAviso(plantillaAviso)
                                scope.launch {
                                    container.sesionRepository
                                        .reprogramarRecordatoriosPendientes()
                                }
                                android.widget.Toast.makeText(
                                    context,
                                    "Mensaje guardado",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Guardar mensaje") }
                        OutlinedButton(
                            onClick = {
                                plantillaAviso =
                                    PreferenciasNotificacion.PLANTILLA_AVISO_POR_DEFECTO
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restaurar") }
                    }

                    Spacer(Modifier.height(16.dp))
                    androidx.compose.material3.HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Revisión de evidencias del día",
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "A la hora que elijas, te preguntamos por las clases " +
                            "del día que siguen sin evidencia: si se tomaron, " +
                            "reprogramaron o cancelaron.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { mostrarPickerEvidencia = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hora actual: " + formatoHora12(evidenciaHora, evidenciaMinuto))
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Contacto y navegación",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Cuando tienes dos apps instaladas, elige con cuál abrir " +
                            "o deja que la app te pregunte cada vez.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("WhatsApp", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OPCIONES_WHATSAPP.forEach { (valor, etiqueta) ->
                            FilterChip(
                                selected = valor == appWhatsApp,
                                onClick = { container.preferenciasContacto.guardarAppWhatsApp(valor) },
                                label = { Text(etiqueta) }
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    androidx.compose.material3.HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    Text("Mapas y navegación", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OPCIONES_MAPAS.forEach { (valor, etiqueta) ->
                            FilterChip(
                                selected = valor == appMapas,
                                onClick = { container.preferenciasContacto.guardarAppMapas(valor) },
                                label = { Text(etiqueta) }
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Términos del formulario",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Texto que ven tus alumnos al inscribirse desde el enlace " +
                            "público. Cada línea es un punto en la lista.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = terminosTexto,
                        onValueChange = {
                            terminosEditando = it
                            avisoTerminos = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        label = { Text("Términos y condiciones") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            enabled = !guardandoTerminos,
                            onClick = {
                                terminosEditando = ConfiguracionRepository.TERMINOS_POR_DEFECTO
                                avisoTerminos = null
                            }
                        ) { Text("Restaurar texto") }
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = terminosCambiaron && !guardandoTerminos,
                            onClick = {
                                val nuevo = terminosEditando?.trim().orEmpty()
                                if (nuevo.isEmpty()) {
                                    avisoTerminos = "El texto no puede estar vacío."
                                    return@Button
                                }
                                guardandoTerminos = true
                                avisoTerminos = null
                                scope.launch {
                                    val ok = container.configuracionRepository
                                        .guardarTerminos(nuevo)
                                    guardandoTerminos = false
                                    avisoTerminos = if (ok) {
                                        terminosEditando = null
                                        "Términos guardados."
                                    } else {
                                        "No se pudo guardar. Revisa tu conexión."
                                    }
                                }
                            }
                        ) {
                            Text(if (guardandoTerminos) "Guardando…" else "Guardar")
                        }
                    }
                    avisoTerminos?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Mensaje de invitación",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Texto con el que compartes el link de inscripción de " +
                            "un alumno nuevo (por WhatsApp, SMS, etc.). El link " +
                            "se agrega automáticamente al final del mensaje.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = mensajeTexto,
                        onValueChange = {
                            mensajeEditando = it
                            avisoMensaje = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        label = { Text("Mensaje al compartir") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            enabled = !guardandoMensaje,
                            onClick = {
                                mensajeEditando =
                                    ConfiguracionRepository.MENSAJE_INVITACION_POR_DEFECTO
                                avisoMensaje = null
                            }
                        ) { Text("Restaurar texto") }
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = mensajeCambio && !guardandoMensaje,
                            onClick = {
                                val nuevo = mensajeEditando?.trim().orEmpty()
                                if (nuevo.isEmpty()) {
                                    avisoMensaje = "El mensaje no puede estar vacío."
                                    return@Button
                                }
                                guardandoMensaje = true
                                avisoMensaje = null
                                scope.launch {
                                    val ok = container.configuracionRepository
                                        .guardarMensajeInvitacion(nuevo)
                                    guardandoMensaje = false
                                    avisoMensaje = if (ok) {
                                        mensajeEditando = null
                                        "Mensaje guardado."
                                    } else {
                                        "No se pudo guardar. Revisa tu conexión."
                                    }
                                }
                            }
                        ) {
                            Text(if (guardandoMensaje) "Guardando…" else "Guardar")
                        }
                    }
                    avisoMensaje?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = onIrAComoUsar
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.HelpOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            "Cómo usar la app",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Guía rápida de cada pantalla.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Solo visible para la cuenta del desarrollador: fuerza un crash
            // para verificar que Crashlytics reporte a la consola de Firebase.
            if (com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia.tiene()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Desarrollador",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Fuerza un cierre de la app para probar que " +
                                "Crashlytics reporte el error en Firebase. " +
                                "Vuelve a abrir la app después del crash para " +
                                "que se envíe el reporte.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { throw RuntimeException("Crash de prueba Crashlytics") },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Forzar crash de prueba") }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Eliminar cuenta",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Borra tu usuario y todos tus datos sincronizados. " +
                            "Esta acción no se puede deshacer. La suscripción se " +
                            "cancela aparte desde Play Store.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { confirmarEliminar = true },
                        enabled = !eliminando,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (eliminando) "Eliminando…" else "Eliminar mi cuenta") }
                    errorEliminar?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (mostrarPickerResumen) {
        HoraEvidenciaDialog(
            horaInicial = resumenHora,
            minutoInicial = resumenMinuto,
            onConfirmar = { h, m ->
                container.preferenciasNotificacion.guardarResumenHora(h, m)
                container.resumenDiario.reprogramar()
                mostrarPickerResumen = false
            },
            onCancelar = { mostrarPickerResumen = false }
        )
    }

    if (mostrarPickerEvidencia) {
        HoraEvidenciaDialog(
            horaInicial = evidenciaHora,
            minutoInicial = evidenciaMinuto,
            onConfirmar = { h, m ->
                container.preferenciasNotificacion.guardarHoraEvidencia(h, m)
                container.recordatorioEvidenciaDiaria.reprogramar()
                mostrarPickerEvidencia = false
            },
            onCancelar = { mostrarPickerEvidencia = false }
        )
    }

    if (confirmarEliminar) {
        AlertDialog(
            onDismissRequest = { confirmarEliminar = false },
            title = { Text("¿Eliminar tu cuenta?") },
            text = {
                Text(
                    "Se borrarán tus alumnos, vehículos, sesiones, pagos y " +
                        "registros de la nube. Los archivos en tu Drive no se " +
                        "tocan; bórralos manualmente si lo deseas."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmarEliminar = false
                        eliminando = true
                        errorEliminar = null
                        scope.launch {
                            ejecutarEliminacion(container).onFailure {
                                errorEliminar = it.message
                                    ?: "No se pudo eliminar la cuenta. Intenta de nuevo."
                            }
                            eliminando = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Sí, eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminar = false }) { Text("Cancelar") }
            }
        )
    }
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

private fun textoEstado(estado: LicenseState): String = when (estado) {
    LicenseState.Cargando -> "Consultando estado…"
    LicenseState.Inactiva ->
        "No tienes una licencia activa: la app muestra publicidad. " +
            "Quítala con un pago único o una suscripción."
    is LicenseState.Activa -> when {
        estado.plan == LicenseState.Plan.UNICO || !estado.autoRenovable ->
            "Licencia activa. Sin publicidad hasta el final del periodo " +
                "(no se renueva sola)."
        else -> {
            val plan = if (estado.plan == LicenseState.Plan.ANUAL) "anual" else "mensual"
            "Plan $plan activo. Se renueva automáticamente."
        }
    }
    is LicenseState.ErrorConexion -> "Sin conexión con Play: ${estado.mensaje}"
}

private fun abrirGestionPlay(context: android.content.Context) {
    val url = "https://play.google.com/store/account/subscriptions" +
        "?sku=${BillingIds.SUBSCRIPTION}&package=${context.packageName}"
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

/**
 * Diálogo con [androidx.compose.material3.TimePicker] para elegir la hora del
 * recordatorio de evidencias del día. Confirma solo cuando el usuario aprieta
 * "Guardar" (no vale con arrastrar la manecilla).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HoraEvidenciaDialog(
    horaInicial: Int,
    minutoInicial: Int,
    onConfirmar: (Int, Int) -> Unit,
    onCancelar: () -> Unit
) {
    val estado = androidx.compose.material3.rememberTimePickerState(
        initialHour = horaInicial,
        initialMinute = minutoInicial,
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Hora de la revisión") },
        text = { androidx.compose.material3.TimePicker(state = estado) },
        confirmButton = {
            Button(onClick = { onConfirmar(estado.hour, estado.minute) }) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

/** Formatea "H:mm a" (ej. 9:00 PM) en la zona horaria local. */
private fun formatoHora12(hora24: Int, minuto: Int): String {
    val h12 = when {
        hora24 == 0 -> 12
        hora24 > 12 -> hora24 - 12
        else -> hora24
    }
    val sufijo = if (hora24 < 12) "AM" else "PM"
    val mm = minuto.toString().padStart(2, '0')
    return "$h12:$mm $sufijo"
}

/**
 * Elimina la cuenta en orden y ABORTA si algún paso falla, para no dejar datos
 * huérfanos en la nube ni cerrar sesión haciéndole creer al usuario que su
 * cuenta se borró cuando no fue así (requisito de eliminación de datos de Play).
 * Devuelve [Result.success] solo si todo el borrado se completó.
 */
private suspend fun ejecutarEliminacion(container: AppContainer): Result<Unit> = runCatching {
    val uid = container.authRepository.usuarioActual()?.uid
        ?: error("No hay una sesión activa.")
    // 1. Borrar TODO en Firestore. Si falla, lanza y no seguimos.
    container.firebaseSync?.eliminarTodoDelUsuario(uid)
    // 2. Borrar el usuario de Auth. Puede pedir re-login reciente.
    try {
        FirebaseAuth.getInstance().currentUser?.delete()?.await()
    } catch (e: FirebaseAuthRecentLoginRequiredException) {
        error(
            "Por seguridad, vuelve a iniciar sesión y luego intenta " +
                "eliminar la cuenta de nuevo."
        )
    }
    // 3. Solo si todo lo anterior salió bien, cerramos sesión.
    container.authRepository.logout()
}
