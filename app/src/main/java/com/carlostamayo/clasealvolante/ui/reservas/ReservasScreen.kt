package com.carlostamayo.clasealvolante.ui.reservas

import com.carlostamayo.clasealvolante.ui.common.ListaCargando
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReservasScreen(
    repo: ReservaRepository,
    cancelaciones: CancelacionRepository,
    accesos: AccesoAgendaRepository,
    alumnos: AlumnoRepository,
    prefsContacto: PreferenciasContacto,
    mensajes: com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes,
    onVolver: () -> Unit
) {
    val vm: ReservasViewModel = viewModel(
        factory = ReservasViewModel.factory(repo, cancelaciones, accesos, alumnos)
    )
    val contacto = rememberContactoLauncher(prefsContacto)
    ContactoDialogs(contacto)
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val reservasCargados by vm.reservas.collectAsState(initial = null)
    val reservas = reservasCargados.orEmpty()
    val peticionesCancelacion by vm.cancelacionesPendientes
        .collectAsState(initial = emptyList())
    val listaAlumnos by vm.alumnosActivos.collectAsState(initial = emptyList())
    val snackbar = remember { SnackbarHostState() }
    var mandandoLink by remember { mutableStateOf(false) }

    LaunchedEffect(vm.aviso) {
        vm.aviso?.let {
            snackbar.showSnackbar(it)
            vm.avisoMostrado()
        }
    }

    vm.confirmandoTope?.let { pendiente ->
        AlertDialog(
            onDismissRequest = vm::cerrarConfirmacionTope,
            title = { Text("¿Agendar igual?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pendiente.mensaje)
                    Text(
                        "El tope es solo para que nadie te cope la agenda " +
                            "desde la web. Tú decides.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = vm::confirmarTope) {
                    Text("Agendar de todas formas")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::cerrarConfirmacionTope) { Text("No, dejar así") }
            }
        )
    }

    vm.eligiendo?.let { estado ->
        SelectorAlumno(
            reserva = estado.reserva,
            candidatos = estado.candidatos,
            onElegir = { vm.aprobar(estado.reserva, it.id) },
            onCancelar = vm::cerrarSelector
        )
    }

    if (mandandoLink) {
        SelectorParaLink(
            alumnos = listaAlumnos,
            onElegir = {
                mandandoLink = false
                vm.enviarLink(contacto, mensajes, it)
            },
            onCancelar = { mandandoLink = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Reservas (${reservas.size + peticionesCancelacion.size})")
                },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { mandandoLink = true }) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Compartir link de agenda"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (reservasCargados == null) {
            ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
        } else if (reservas.isEmpty() && peticionesCancelacion.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "No hay reservas pendientes.\n\n" +
                        "Mándales tu link de agenda a los alumnos: escogen " +
                        "el horario que les sirva y la reserva aparece aquí " +
                        "para que la apruebes.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { mandandoLink = true },
                    modifier = Modifier.padding(top = 20.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text("  Compartir link de agenda")
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Las cancelaciones van primero: son urgentes (liberan un cupo que
            // otro alumno podría tomar) y suelen llegar con el tiempo encima.
            if (peticionesCancelacion.isNotEmpty()) {
                item {
                    Text(
                        "Piden cancelar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                items(peticionesCancelacion, key = { it.peticion.id }) { detalle ->
                    CancelacionCard(
                        detalle = detalle,
                        onAceptar = {
                            vm.aceptarCancelacion(detalle.peticion, contacto, mensajes)
                        },
                        onRechazar = { vm.rechazarCancelacion(detalle.peticion) }
                    )
                }
            }

            if (reservas.isNotEmpty()) {
                item {
                    Text(
                        "Piden clase",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                item {
                    Text(
                        "Al aprobar se agenda la clase y se programa el aviso al " +
                            "alumno. Se revisa de nuevo que la hora siga libre y " +
                            "que tengas vehículo sin Pico y Placa ese día. Si el " +
                            "alumno se pasa del tope de clases, te pregunto antes " +
                            "de agendar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(reservas, key = { it.id }) { reserva ->
                    ReservaCard(
                        reserva = reserva,
                        onAprobar = { vm.aprobar(reserva) },
                        onRechazar = { vm.rechazar(reserva) }
                    )
                }
            }
        }
    }
}
