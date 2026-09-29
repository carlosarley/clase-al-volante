package com.carlostamayo.clasealvolante.ui.ayuda

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Pantalla de ayuda con secciones colapsables por feature. Es estática (no
 * depende de datos) y vive bajo Cuenta → "Cómo usar la app". Si en el futuro
 * cambia un flujo de uso, edita aquí el `Seccion` correspondiente — no hay
 * estado ni cache que invalidar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComoUsarScreen(
    onVolver: () -> Unit,
    /** Vuelve a Inicio y muestra otra vez la bienvenida y el recorrido. */
    onVerRecorrido: () -> Unit
) {
    val secciones = remember { construirSecciones() }
    var abierta by remember { mutableStateOf<String?>(secciones.first().titulo) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cómo usar la app") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "Aquí tienes un resumen rápido de cada parte. Toca cada " +
                        "sección para ver los pasos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                FilledTonalButton(onClick = onVerRecorrido, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Ver de nuevo la bienvenida")
                }
            }
            items(secciones, key = { it.titulo }) { seccion ->
                SeccionCard(
                    seccion = seccion,
                    expandida = abierta == seccion.titulo,
                    onToggle = {
                        abierta = if (abierta == seccion.titulo) null else seccion.titulo
                    }
                )
            }
        }
    }
}

private data class Seccion(
    val icono: ImageVector,
    val titulo: String,
    val resumen: String,
    val pasos: List<String>,
    val tip: String? = null
)

@Composable
private fun SeccionCard(
    seccion: Seccion,
    expandida: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onToggle
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    seccion.icono,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        seccion.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        seccion.resumen,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    if (expandida) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expandida) "Contraer" else "Expandir"
                )
            }
            AnimatedVisibility(visible = expandida) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    seccion.pasos.forEachIndexed { idx, paso ->
                        Row(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                "${idx + 1}.",
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(paso, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (seccion.tip != null) {
                        Spacer(Modifier.height(8.dp))
                        Card(
                            colors = androidx.compose.material3.CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Text(
                                "💡 ${seccion.tip}",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun construirSecciones(): List<Seccion> = listOf(
    Seccion(
        icono = Icons.Filled.Home,
        titulo = "Inicio",
        resumen = "Resumen del día y atajos rápidos.",
        pasos = listOf(
            "Arriba ves el saludo y las solicitudes nuevas pendientes con " +
                "botones Aprobar / Eliminar.",
            "El resumen muestra Pico y Placa de hoy y cuáles de tus vehículos " +
                "tienen restricción.",
            "Debajo aparecen tus clases del día con accesos a Llamar, " +
                "WhatsApp y Waze.",
            "El botón \"Sincronizar ahora\" empuja todo a Drive y Firestore."
        ),
        tip = "Toca tu foto de perfil arriba a la derecha para entrar a tu cuenta."
    ),
    Seccion(
        icono = Icons.Filled.CalendarMonth,
        titulo = "Calendario",
        resumen = "Agendar, editar, cancelar y registrar evidencia.",
        pasos = listOf(
            "Toca un día del calendario para ver las clases programadas.",
            "Con el botón + agendas una nueva clase: alumno, vehículo, hora " +
                "y duración.",
            "Cada tarjeta de clase tiene botones para llamar al alumno, abrir " +
                "WhatsApp o ir a su dirección en Waze.",
            "Cuando termines la clase, toca \"Tomar evidencia\" para subir " +
                "una foto a Drive y marcarla como tomada."
        ),
        tip = "La app te avisa si la fecha tiene Pico y Placa para ese vehículo."
    ),
    Seccion(
        icono = Icons.Filled.People,
        titulo = "Alumnos",
        resumen = "Inscribir, editar y ver el progreso.",
        pasos = listOf(
            "Toca + para añadir un alumno manualmente, o usa \"Compartir " +
                "link de inscripción\" para que lo haga desde el celular.",
            "Cuando un alumno se inscriba por el link, te aparecerá una " +
                "notificación en Inicio para Aprobar o Eliminar la solicitud.",
            "Filtra con las pestañas Todos / Carro / Moto y busca por " +
                "nombre, teléfono, profesión o categoría.",
            "Toca una tarjeta para ver el historial completo del alumno; " +
                "el menú de tres puntos te deja marcarlo como terminado o eliminarlo."
        ),
        tip = "La barra de progreso muestra en qué etapa va (1 de 6, 2 de 6...)."
    ),
    Seccion(
        icono = Icons.Filled.DirectionsCar,
        titulo = "Vehículos",
        resumen = "Registrar carros y motos para Pico y Placa.",
        pasos = listOf(
            "Toca + y escribe la placa y el tipo (Carro o Moto).",
            "Cada vehículo se evalúa contra el Pico y Placa de Bogotá " +
                "para avisarte qué día puede salir.",
            "Para eliminar un vehículo, usa el icono de papelera de la tarjeta."
        )
    ),
    Seccion(
        icono = Icons.Filled.Payments,
        titulo = "Pagos",
        resumen = "Registrar pagos y ver totales por mes.",
        pasos = listOf(
            "Con las flechas de arriba navegas entre meses; la tarjeta de " +
                "resumen muestra el total cobrado en el mes seleccionado.",
            "Toca + para registrar un pago: alumno, monto, concepto y método.",
            "Al final del mes aparecen los alumnos que terminaron su proceso, " +
                "útil para hacer cierre."
        )
    ),
    Seccion(
        icono = Icons.Filled.Traffic,
        titulo = "Pico y Placa",
        resumen = "Cómo se calcula la restricción.",
        pasos = listOf(
            "La app aplica el esquema de Bogotá: días pares restringen " +
                "placas 1-5, días impares 6-9-0 (motos exentas).",
            "Festivos nacionales y fines de semana quedan libres " +
                "automáticamente.",
            "En el inicio te dice qué dígitos están restringidos hoy y " +
                "marca tus vehículos en rojo si tienen restricción."
        ),
        tip = "Si el esquema cambia, se actualiza con la próxima versión de la app."
    ),
    Seccion(
        icono = Icons.Filled.MarkEmailUnread,
        titulo = "Solicitudes de alumnos",
        resumen = "Cómo entran los alumnos por el formulario web.",
        pasos = listOf(
            "Desde Alumnos, toca \"Compartir link de inscripción\" y mándalo " +
                "por WhatsApp.",
            "Cuando el alumno llene el formulario, te llega una notificación " +
                "azul arriba en Inicio.",
            "Aprobar lo crea como alumno en tu lista; Eliminar lo descarta " +
                "sin guardar nada."
        )
    ),
    Seccion(
        icono = Icons.Filled.CloudSync,
        titulo = "Sincronización y Drive",
        resumen = "Cómo se guardan tus datos.",
        pasos = listOf(
            "La app sincroniza automáticamente con Firestore y sube las " +
                "fotos de evidencia a tu Google Drive.",
            "Si sospechas que algo no se subió, pulsa \"Sincronizar ahora\" " +
                "en Inicio.",
            "Tus datos siguen visibles sin internet y se reenvían cuando " +
                "vuelvas a tener conexión."
        ),
        tip = "Las fotos quedan en una carpeta de Drive llamada \"Clase al Volante\"."
    )
)
