package com.carlostamayo.clasealvolante.ui.solicitudes

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.repository.SolicitudAlumno
import com.carlostamayo.clasealvolante.data.repository.SolicitudRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SolicitudesViewModel(private val repo: SolicitudRepository) : ViewModel() {
    val solicitudes = repo.observar()

    fun aprobar(s: SolicitudAlumno) {
        viewModelScope.launch { repo.aprobar(s) }
    }

    fun rechazar(s: SolicitudAlumno) {
        viewModelScope.launch { repo.rechazar(s) }
    }

    companion object {
        fun factory(repo: SolicitudRepository) = viewModelFactory {
            initializer { SolicitudesViewModel(repo) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolicitudesScreen(
    repo: SolicitudRepository,
    onVolver: () -> Unit
) {
    val vm: SolicitudesViewModel = viewModel(factory = SolicitudesViewModel.factory(repo))
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val solicitudesCargados by vm.solicitudes.collectAsState(initial = null)
    val solicitudes = solicitudesCargados.orEmpty()

    PantallaConCabecera(
        titulo = "Solicitudes (${solicitudes.size})",
        tema = TemaCabecera.INSCRIPCIONES,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver"
                )
            }
        }
    ) { padding ->
        if (solicitudesCargados == null) {
            ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
        } else if (solicitudes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No hay solicitudes pendientes.\n\n" +
                        "Cuando un alumno llene el formulario web aparecerá aquí.",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@PantallaConCabecera
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "Revisa cada solicitud antes de aprobar. Al aprobar se " +
                        "crea el alumno en tu lista; al rechazar se borra " +
                        "definitivamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            items(solicitudes, key = { it.id }) { s ->
                SolicitudCard(
                    solicitud = s,
                    onAprobar = { vm.aprobar(s) },
                    onRechazar = { vm.rechazar(s) }
                )
            }
        }
    }
}

private val fmtSolicitud = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("es", "CO"))

@Composable
private fun SolicitudCard(
    solicitud: SolicitudAlumno,
    onAprobar: () -> Unit,
    onRechazar: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                solicitud.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Recibida el ${fmtSolicitud.format(Date(solicitud.createdAt))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Tel: ${solicitud.telefono}",
                modifier = Modifier.padding(top = 8.dp)
            )
            if (solicitud.cedula.isNotBlank()) {
                val expTxt = if (solicitud.fechaExpedicion.isNotBlank()) " · Exp: ${solicitud.fechaExpedicion}" else ""
                Text("CC: ${solicitud.cedula}$expTxt")
            }
            if (solicitud.direccion.isNotBlank()) {
                Text("Dirección: ${solicitud.direccion}")
            }
            if (solicitud.profesion.isNotBlank()) {
                Text("Profesión: ${solicitud.profesion}")
            }
            val cats = buildList {
                if (solicitud.categoriaCarro.isNotBlank()) add("🚗 ${solicitud.categoriaCarro}")
                if (solicitud.categoriaMoto.isNotBlank()) add("🏍 ${solicitud.categoriaMoto}")
            }.joinToString("  ·  ")
            if (cats.isNotEmpty()) Text("Categoría: $cats")
            if (solicitud.paqueteClases > 0) {
                Text("Paquete: ${solicitud.paqueteClases} clases")
            }
            Text(
                "Modalidad: " + if (solicitud.modalidad == ModalidadAlumno.REFUERZO)
                    "Refuerzo" else "Normal"
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                OutlinedButton(
                    onClick = onRechazar,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null)
                    Text(" Rechazar")
                }
                Button(
                    onClick = onAprobar,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Text(" Aprobar")
                }
            }
        }
    }
}
