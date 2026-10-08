package com.carlostamayo.clasealvolante.ui.reservas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.CancelacionPendiente
import com.carlostamayo.clasealvolante.data.repository.CancelacionRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoCancelacion
import com.carlostamayo.clasealvolante.data.repository.ReservaPendiente
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.carlostamayo.clasealvolante.data.repository.ReservaRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoAprobacion
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.LinkAgenda
import kotlinx.coroutines.launch

@Composable
internal fun CancelacionCard(
    detalle: CancelacionConDetalle,
    onAceptar: () -> Unit,
    onRechazar: () -> Unit
) {
    val cambio = detalle.nuevaHora
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (cambio != null) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                detalle.alumnoNombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (cambio != null) {
                Text(
                    if (detalle.peticion.nuevasClases != null) "Quiere cambiar su clase"
                    else "Quiere cambiar la hora de su clase",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    "De: ${detalle.cuando}",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "A: $cambio",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    detalle.cuando,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (detalle.peticion.motivo.isNotBlank()) {
                Text(
                    "Motivo: ${detalle.peticion.motivo}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                if (cambio != null) {
                    "Si apruebas, la clase queda como pide y lo que libere se " +
                        "vuelve a ofrecer. Si no te sirve, déjala igual."
                } else {
                    "Si aceptas, la clase queda cancelada y el cupo se libera. " +
                        "Si el aviso llegó tarde según tus términos, descártala y " +
                        "cóbrale la clase."
                },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                OutlinedButton(onClick = onRechazar, modifier = Modifier.weight(1f)) {
                    // Sin ícono en el cambio: a 340dp "Dejarla igual" no cabe
                    // con él y el botón queda más alto que el de al lado.
                    if (cambio == null) Icon(Icons.Rounded.Close, contentDescription = null)
                    Text(
                        if (cambio != null) "Dejarla igual" else " Descartar",
                        maxLines = 1
                    )
                }
                Button(onClick = onAceptar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Text(if (cambio != null) " Aprobar" else " Cancelar clase")
                }
            }
        }
    }
}

@Composable
internal fun ReservaCard(
    reserva: ReservaPendiente,
    onAprobar: () -> Unit,
    onRechazar: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                reserva.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                reserva.textoFechaHora(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                buildString {
                    append(if (reserva.tipoClase == TipoVehiculo.MOTO) "🏍 " else "🚗 ")
                    append(reserva.numeroClases)
                    append(if (reserva.numeroClases == 1) " clase de " else " clases de ")
                    append(if (reserva.tipoClase == TipoVehiculo.MOTO) "moto" else "carro")
                    append(" (${LimitesReserva.duracionTexto(reserva.numeroClases, reserva.minutosPorClase)})")
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Tel: ${reserva.telefono}", modifier = Modifier.padding(top = 6.dp))
            if (reserva.notas.isNotBlank()) {
                Text(
                    "Nota: ${reserva.notas}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                OutlinedButton(onClick = onRechazar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                    Text(" Rechazar")
                }
                Button(onClick = onAprobar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Text(" Aprobar")
                }
            }
        }
    }
}

/**
 * Escoge a qué alumno mandarle su link personal de agenda. Solo salen alumnos
 * activos con teléfono: sin número no hay a dónde mandarlo.
 */
@Composable
internal fun SelectorParaLink(
    alumnos: List<AlumnoEntity>,
    onElegir: (AlumnoEntity) -> Unit,
    onCancelar: () -> Unit
) {
    val conTelefono = alumnos.filter { it.telefono.isNotBlank() }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("¿A quién le mandas el link?") },
        text = {
            if (conTelefono.isEmpty()) {
                Text(
                    "No tienes alumnos activos con teléfono. Inscríbelos " +
                        "primero para poder mandarles el link de agenda."
                )
            } else {
                Column {
                    Text(
                        "Cada alumno recibe un link distinto: solo él puede " +
                            "usarlo y solo le muestra las categorías que tiene " +
                            "asignadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 12.dp)) {
                        items(conTelefono, key = { it.id }) { alumno ->
                            TextButton(
                                onClick = { onElegir(alumno) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(alumno.nombre, fontWeight = FontWeight.Medium)
                                    Text(
                                        categoriasTexto(alumno),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCancelar) { Text("Cerrar") } }
    )
}

/** "🚗 B1 · 🏍 A2", o el aviso de que todavía no tiene categoría asignada. */
internal fun categoriasTexto(alumno: AlumnoEntity): String {
    val partes = buildList {
        if (alumno.categoriaCarro.isNotBlank()) add("🚗 ${alumno.categoriaCarro}")
        if (alumno.categoriaMoto.isNotBlank()) add("🏍 ${alumno.categoriaMoto}")
    }
    return if (partes.isEmpty()) "Sin categoría asignada — verá carro y moto"
    else partes.joinToString("  ·  ")
}

/**
 * El teléfono de la reserva no coincidió con ningún alumno (escribió el número
 * distinto, o lo apartó un familiar). El instructor escoge a quién asignarla.
 */
@Composable
internal fun SelectorAlumno(
    reserva: ReservaPendiente,
    candidatos: List<AlumnoEntity>,
    onElegir: (AlumnoEntity) -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("¿De quién es esta reserva?") },
        text = {
            Column {
                Text(
                    "\"${reserva.nombre}\" (${reserva.telefono}) no coincide " +
                        "con ningún alumno registrado. Escoge a quién " +
                        "corresponde la clase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 12.dp)) {
                    items(candidatos, key = { it.id }) { alumno ->
                        TextButton(
                            onClick = { onElegir(alumno) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(alumno.nombre, fontWeight = FontWeight.Medium)
                                if (alumno.telefono.isNotBlank()) {
                                    Text(
                                        alumno.telefono,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}
