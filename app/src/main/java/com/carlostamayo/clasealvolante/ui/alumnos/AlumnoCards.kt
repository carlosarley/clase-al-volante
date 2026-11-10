package com.carlostamayo.clasealvolante.ui.alumnos

import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.domain.etapas.CATEGORIAS_CARRO
import com.carlostamayo.clasealvolante.domain.etapas.CATEGORIAS_MOTO
import com.carlostamayo.clasealvolante.domain.etapas.calcularEstado
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.ui.common.DialogoFormulario
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import com.carlostamayo.clasealvolante.ui.common.SeccionFormulario
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.DireccionColombia
import com.carlostamayo.clasealvolante.util.coincideBusqueda
import com.carlostamayo.clasealvolante.util.normalizarBusqueda
import com.carlostamayo.clasealvolante.util.AccionesContacto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlumnoCard(
    alumno: AlumnoEntity,
    conteoFlow: Flow<com.carlostamayo.clasealvolante.data.repository.ConteoClases>,
    contacto: ContactoLauncher,
    onEditar: () -> Unit,
    onVerHistorial: () -> Unit,
    onMarcarTerminado: () -> Unit,
    onEliminar: () -> Unit
) {
    val context = LocalContext.current
    val conteo by conteoFlow.collectAsState(
        initial = com.carlostamayo.clasealvolante.data.repository.ConteoClases(0, 0)
    )
    var menuAbierto by remember { mutableStateOf(false) }
    val estado = remember(alumno.etapas) { calcularEstado(alumno.etapas) }

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onVerHistorial)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(alumno.nombre, style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        if (alumno.categoriaCarro.isNotBlank()) {
                            CategoriaChip(alumno.categoriaCarro, TipoVehiculo.CARRO)
                        }
                        if (alumno.categoriaMoto.isNotBlank()) {
                            CategoriaChip(alumno.categoriaMoto, TipoVehiculo.MOTO)
                        }
                        when (alumno.modalidad) {
                            ModalidadAlumno.REFUERZO -> ModalidadChip("Refuerzo", MaterialTheme.coloresApp.avisoContainer, MaterialTheme.coloresApp.onAvisoContainer)
                            ModalidadAlumno.RECATEGORIZACION -> {
                                ModalidadChip("Recat.", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                EtapaChip(estado.etiqueta, estado.color)
                            }
                            ModalidadAlumno.NORMAL -> EtapaChip(estado.etiqueta, estado.color)
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEditar) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar alumno")
                    }
                    IconButton(onClick = { menuAbierto = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones")
                    }
                    DropdownMenu(
                        expanded = menuAbierto,
                        onDismissRequest = { menuAbierto = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Marcar como terminó") },
                            leadingIcon = {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            },
                            onClick = {
                                menuAbierto = false
                                onMarcarTerminado()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Delete, contentDescription = null)
                            },
                            onClick = {
                                menuAbierto = false
                                onEliminar()
                            }
                        )
                    }
                }
            }
            Text("Tel: ${alumno.telefono.ifBlank { "—" }}")
            if (alumno.cedula.isNotBlank()) {
                val expTxt = if (alumno.fechaExpedicion.isNotBlank()) " · Exp: ${alumno.fechaExpedicion}" else ""
                Text("CC: ${alumno.cedula}$expTxt")
            }
            Text("Dirección: ${alumno.direccion.ifBlank { "—" }}")
            Text("Profesión: ${alumno.profesion.ifBlank { "—" }}")
            val carroTxt = if (alumno.clasesAsignadasCarro > 0)
                "${conteo.carro}/${alumno.clasesAsignadasCarro}" else conteo.carro.toString()
            val motoTxt = if (alumno.clasesAsignadasMoto > 0)
                "${conteo.moto}/${alumno.clasesAsignadasMoto}" else conteo.moto.toString()
            Text("Clases: 🚗 $carroTxt carro · 🏍 $motoTxt moto")
            if (alumno.notas.isNotBlank()) {
                Text(
                    "Notas: ${alumno.notas}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Barra de progreso de etapas (oculta para alumnos de refuerzo,
            // que no siguen el proceso de checklist).
            // La barra de progreso aplica a NORMAL y RECATEGORIZACION (ambas
            // siguen el checklist de 6 etapas). Refuerzo no tiene checklist.
            if (alumno.modalidad != ModalidadAlumno.REFUERZO) {
                BarraProgresoEtapa(
                    fraccion = estado.fraccion,
                    color = estado.color,
                    etiqueta = "Etapa ${estado.completadas}/6 · ${estado.etiqueta}"
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledIconButton(onClick = { AccionesContacto.llamar(context, alumno.telefono) }) {
                    Icon(Icons.Rounded.Call, contentDescription = "Llamar")
                }
                FilledIconButton(onClick = { contacto.whatsApp(alumno.telefono) }) {
                    Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = "WhatsApp")
                }
                FilledIconButton(onClick = { contacto.mapas(alumno.direccion) }) {
                    Icon(Icons.Rounded.Navigation, contentDescription = "Abrir en mapa")
                }
                FilledIconButton(onClick = onVerHistorial) {
                    Icon(Icons.Rounded.History, contentDescription = "Ver historial")
                }
            }
        }
    }
}

@Composable
internal fun CategoriaChip(categoria: String, tipo: TipoVehiculo) {
    val container = when (tipo) {
        TipoVehiculo.MOTO -> MaterialTheme.coloresApp.motoContainer
        TipoVehiculo.CARRO -> MaterialTheme.coloresApp.carroContainer
    }
    val onContainer = when (tipo) {
        TipoVehiculo.MOTO -> MaterialTheme.coloresApp.onMotoContainer
        TipoVehiculo.CARRO -> MaterialTheme.coloresApp.onCarroContainer
    }
    AssistChip(
        onClick = {},
        label = { Text(categoria, fontWeight = FontWeight.SemiBold) },
        leadingIcon = {
            val icono = if (tipo == TipoVehiculo.MOTO) Icons.Rounded.TwoWheeler
            else Icons.Rounded.DirectionsCar
            Icon(icono, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = container,
            labelColor = onContainer,
            leadingIconContentColor = onContainer
        )
    )
}

@Composable
internal fun ModalidadChip(texto: String, container: Color, onContainer: Color) {
    AssistChip(
        onClick = {},
        label = { Text(texto, fontWeight = FontWeight.SemiBold) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = container,
            labelColor = onContainer
        )
    )
}

@Composable
internal fun EtapaChip(texto: String, color: Color) {
    AssistChip(
        onClick = {},
        label = { Text(texto, fontWeight = FontWeight.SemiBold) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = color.copy(alpha = 0.15f),
            labelColor = color
        )
    )
}

@Composable
internal fun BarraProgresoEtapa(fraccion: Float, color: Color, etiqueta: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        LinearProgressIndicator(
            progress = { fraccion.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.18f)
        )
        Text(
            etiqueta,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * Tarjeta resumida de un alumno que ya terminó su proceso. Mantiene los datos
 * útiles para contactarlo y reactivarlo si pide clases de refuerzo, sin las
 * fotos (que se borran al cerrar el proceso). Tocarla abre el detalle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlumnoTerminadoCard(
    alumno: AlumnoEntity,
    conteoFlow: Flow<com.carlostamayo.clasealvolante.data.repository.ConteoClases>,
    ahoraMillis: Long,
    contacto: ContactoLauncher,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val conteo by conteoFlow.collectAsState(
        initial = com.carlostamayo.clasealvolante.data.repository.ConteoClases(0, 0)
    )
    val terminadoTexto = alumno.terminadoAt
        ?.let { "Terminó " + tiempoRelativoTerminado(ahoraMillis - it).lowercase() }
        ?: "Terminó"
    val categorias = buildList {
        if (alumno.categoriaCarro.isNotBlank()) add("🚗 ${alumno.categoriaCarro}")
        if (alumno.categoriaMoto.isNotBlank()) add("🏍 ${alumno.categoriaMoto}")
    }.joinToString("  ·  ")
    // "X/Y" si tenían paquete asignado, si no solo el total tomado.
    val carroTxt = if (alumno.clasesAsignadasCarro > 0)
        "${conteo.carro}/${alumno.clasesAsignadasCarro}" else conteo.carro.toString()
    val motoTxt = if (alumno.clasesAsignadasMoto > 0)
        "${conteo.moto}/${alumno.clasesAsignadasMoto}" else conteo.moto.toString()
    val partesClases = buildList {
        if (alumno.categoriaCarro.isNotBlank() || conteo.carro > 0) add("🚗 $carroTxt carro")
        if (alumno.categoriaMoto.isNotBlank() || conteo.moto > 0) add("🏍 $motoTxt moto")
    }

    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                alumno.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "✅ $terminadoTexto",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (categorias.isNotEmpty()) {
                Text(categorias, style = MaterialTheme.typography.bodySmall)
            }
            if (partesClases.isNotEmpty()) {
                Text(
                    "Terminó con: ${partesClases.joinToString(" · ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text("Tel: ${alumno.telefono.ifBlank { "—" }}")
            if (alumno.direccion.isNotBlank()) {
                Text("Dirección: ${alumno.direccion}")
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledIconButton(
                    onClick = { AccionesContacto.llamar(context, alumno.telefono) }
                ) { Icon(Icons.Rounded.Call, contentDescription = "Llamar") }
                FilledIconButton(
                    onClick = { contacto.whatsApp(alumno.telefono) }
                ) { Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = "WhatsApp") }
                if (alumno.direccion.isNotBlank()) {
                    FilledIconButton(
                        onClick = { contacto.mapas(alumno.direccion) }
                    ) { Icon(Icons.Rounded.Navigation, contentDescription = "Abrir en mapa") }
                }
            }
        }
    }
}

internal fun tiempoRelativoTerminado(deltaMs: Long): String = when {
    deltaMs < 60_000 -> "Hace un momento"
    deltaMs < 3_600_000 -> "Hace ${deltaMs / 60_000} min"
    deltaMs < 86_400_000 -> "Hace ${deltaMs / 3_600_000} h"
    else -> "Hace ${deltaMs / 86_400_000} d"
}
