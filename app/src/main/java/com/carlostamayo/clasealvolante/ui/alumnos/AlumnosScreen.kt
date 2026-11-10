package com.carlostamayo.clasealvolante.ui.alumnos

import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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

/** Pestañas disponibles en la pantalla de Alumnos. */
internal enum class FiltroTipo(val titulo: String) {
    TODOS("Todos"),
    CARRO("Carro"),
    MOTO("Moto"),
    TERMINADOS("Terminados")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlumnosScreen(
    repo: AlumnoRepository,
    configRepo: com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository,
    onVerHistorial: (Long) -> Unit,
    prefsContacto: PreferenciasContacto,
    /** Si la invitación va con texto o solo con el link. */
    mensajes: com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes,
    /** Ciudad del instructor: se le agrega a la dirección al abrir el mapa. */
    ciudad: String = ""
) {
    val vm: AlumnosViewModel = viewModel(factory = AlumnosViewModel.factory(repo))
    val contacto = rememberContactoLauncher(prefsContacto, ciudad)
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val alumnosCargados by vm.alumnos.collectAsState(initial = null)
    val alumnos = alumnosCargados.orEmpty()
    val terminados by vm.terminados.collectAsState(initial = emptyList())
    val fotosViejas by vm.fotosTerminadosViejos.collectAsState(initial = emptyList())
    val context = LocalContext.current
    var mostrarNuevo by remember { mutableStateOf(value = false) }
    var alumnoAEditar by remember { mutableStateOf<AlumnoEntity?>(null) }
    var alumnoAEliminar by remember { mutableStateOf<AlumnoEntity?>(null) }
    var consulta by remember { mutableStateOf("") }
    var filtro by remember { mutableStateOf(FiltroTipo.TODOS) }

    val alumnosFiltrados = remember(alumnos, consulta, filtro) {
        val porBusqueda = if (consulta.isBlank()) alumnos
        else {
            val q = consulta.normalizarBusqueda()
            alumnos.filter { it.coincideCon(q) }
        }
        when (filtro) {
            FiltroTipo.TODOS -> porBusqueda
            FiltroTipo.CARRO -> porBusqueda.filter { coincideTipo(it, TipoVehiculo.CARRO) }
            FiltroTipo.MOTO -> porBusqueda.filter { coincideTipo(it, TipoVehiculo.MOTO) }
            FiltroTipo.TERMINADOS -> emptyList()
        }
    }
    val terminadosFiltrados = remember(terminados, consulta) {
        if (consulta.isBlank()) terminados
        else {
            val q = consulta.normalizarBusqueda()
            terminados.filter { it.coincideCon(q) }
        }
    }
    // Congelamos "ahora" cuando cambia la lista para que "Hace X min"
    // no se reescriba en cada recomposición.
    val ahoraMillis = remember(terminados) { System.currentTimeMillis() }

    PantallaConCabecera(
        titulo = "Alumnos",
        tema = TemaCabecera.ALUMNOS,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { mostrarNuevo = true },
                modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.ALUMNOS_AGREGAR)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Agregar alumno")
            }
        }
    ) { padding ->
        if (alumnosCargados == null) {
            ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
        } else if (alumnos.isEmpty() && terminados.isEmpty()) {
            EmptyState(
                modifier = Modifier.fillMaxSize().padding(padding),
                icono = Icons.Rounded.People,
                titulo = "Aún no tienes alumnos",
                descripcion = "Agrega tu primer alumno o comparte el link de " +
                    "inscripción para que se registre desde el celular.",
                accion = EmptyStateAccion(
                    texto = "Agregar alumno",
                    icono = Icons.Rounded.Add,
                    onClick = { mostrarNuevo = true }
                )
            )
            return@PantallaConCabecera
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.ALUMNOS_FILTRO)) {
                SelectorFiltroAlumnos(filtro = filtro, onFiltro = { filtro = it })
            }

            Spacer(Modifier.height(12.dp))

            // Buscador en cápsula, sin borde, como el selector de arriba.
            OutlinedTextField(
                value = consulta,
                onValueChange = { consulta = it },
                modifier = Modifier.fillMaxWidth().objetivoRecorrido(ObjetivoRecorrido.ALUMNOS_BUSCAR),
                singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                placeholder = { Text("Buscar por nombre, teléfono, profesión o categoría") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (consulta.isNotEmpty()) {
                        IconButton(onClick = { consulta = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda")
                        }
                    }
                }
            )

            if (filtro == FiltroTipo.TERMINADOS) {
                if (terminadosFiltrados.isEmpty()) {
                    Text(
                        if (consulta.isNotBlank())
                            "No se encontraron alumnos terminados para \"$consulta\"."
                        else "Aún no hay alumnos terminados.",
                        modifier = Modifier.padding(top = 16.dp)
                    )
                } else {
                    Text(
                        "Su info se conserva por si vuelven por clases de " +
                            "refuerzo. Las fotos del registro se borraron al cerrar " +
                            "el proceso; las de las clases, al mes de terminar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    if (fotosViejas.isNotEmpty()) {
                        TarjetaFotosTerminados(
                            total = fotosViejas.size,
                            respaldadas = fotosViejas.count { it.fotoEvidenciaDriveId != null },
                            onBorrar = { soloRespaldadas ->
                                vm.liberarFotosTerminados(soloRespaldadas) { n ->
                                    android.widget.Toast.makeText(
                                        context,
                                        if (n == 1) "Se borró 1 foto del celular."
                                        else "Se borraron $n fotos del celular.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(terminadosFiltrados, key = { "terminado-${it.id}" }) { alumno ->
                            AlumnoTerminadoCard(
                                alumno = alumno,
                                conteoFlow = vm.clasesPorTipo(alumno.id),
                                ahoraMillis = ahoraMillis,
                                contacto = contacto
                            ) { onVerHistorial(alumno.id) }
                        }
                    }
                }
            } else if (alumnosFiltrados.isEmpty()) {
                Text(
                    when {
                        consulta.isNotBlank() -> "No se encontraron alumnos para \"$consulta\"."
                        filtro == FiltroTipo.CARRO -> "Aún no hay alumnos de carro."
                        filtro == FiltroTipo.MOTO -> "Aún no hay alumnos de moto."
                        else -> "Aún no hay alumnos activos."
                    },
                    modifier = Modifier.padding(top = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(alumnosFiltrados, key = { it.id }) { alumno ->
                        AlumnoCard(
                            alumno = alumno,
                            conteoFlow = vm.clasesPorTipo(alumno.id),
                            contacto = contacto,
                            onEditar = { alumnoAEditar = alumno },
                            onVerHistorial = { onVerHistorial(alumno.id) },
                            onMarcarTerminado = { vm.marcarTerminado(alumno, terminado = true) },
                            onEliminar = { alumnoAEliminar = alumno }
                        )
                    }
                }
            }
        }
    }

    ContactoDialogs(contacto)

    val textoInvitacion by configRepo.observarMensajeInvitacion().collectAsState(
        initial = com.carlostamayo.clasealvolante.data.repository
            .ConfiguracionRepository.MENSAJE_INVITACION_POR_DEFECTO
    )
    val invitacionActiva by mensajes
        .activo(com.carlostamayo.clasealvolante.data.preferencias.TipoMensaje.INVITACION)
        .collectAsState()
    // Apagada, se comparte solo el link.
    val mensajeInvitacion = if (invitacionActiva) textoInvitacion else ""

    if (mostrarNuevo) {
        FormularioAlumnoDialog(
            titulo = "Nuevo alumno",
            inicial = null,
            mensajeInvitacion = mensajeInvitacion,
            onConfirmar = { datos ->
                vm.guardar(datos)
                mostrarNuevo = false
            },
            onCancelar = { mostrarNuevo = false }
        )
    }

    alumnoAEditar?.let { actual ->
        FormularioAlumnoDialog(
            titulo = "Editar alumno",
            inicial = actual,
            mensajeInvitacion = mensajeInvitacion,
            onConfirmar = { datos ->
                vm.actualizar(actual, datos)
                alumnoAEditar = null
            },
            onCancelar = { alumnoAEditar = null }
        )
    }

    alumnoAEliminar?.let { actual ->
        AlertDialog(
            onDismissRequest = { alumnoAEliminar = null },
            title = { Text("¿Eliminar a ${actual.nombre}?") },
            text = {
                Text(
                    "Se borrarán todas sus clases, pagos y fotos del dispositivo " +
                        "y de la nube. No se puede deshacer."
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.eliminar(actual)
                    alumnoAEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { alumnoAEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

/**
 * Un alumno cuenta para la pestaña de un tipo si tiene asignada la categoría
 * de ese tipo (un alumno puede tener Carro Y Moto a la vez y aparecer en ambas
 * pestañas). Si no hay categorías definidas, caemos al cupo de clases.
 */
internal fun coincideTipo(alumno: AlumnoEntity, tipo: TipoVehiculo): Boolean {
    return when (tipo) {
        TipoVehiculo.CARRO ->
            (alumno.categoriaCarro.isNotBlank()) ||
                (alumno.categoriaMoto.isBlank() && alumno.clasesAsignadasCarro > 0)
        TipoVehiculo.MOTO ->
            (alumno.categoriaMoto.isNotBlank()) ||
                (alumno.categoriaCarro.isBlank() && alumno.clasesAsignadasMoto > 0)
    }
}

/**
 * Comparte por WhatsApp/SMS/etc. el link del formulario web público de
 * inscripción, llevando el UID del instructor para que la solicitud
 * resultante se asocie a él. El texto del mensaje es editable desde
 * "Mi cuenta"; el link se agrega siempre al final. Si no hay usuario
 * autenticado en Firebase, muestra un Toast.
 */
internal fun compartirLinkInscripcion(
    context: android.content.Context,
    mensajeInvitacion: String
) {
    val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    if (uid.isNullOrBlank()) {
        android.widget.Toast.makeText(
            context,
            "Necesitas haber iniciado sesión para compartir el link.",
            android.widget.Toast.LENGTH_LONG
        ).show()
        return
    }
    val url = "https://clase-al-volante.web.app/registro?ref=$uid"
    // Invitación apagada: llega vacía y se comparte solo el link.
    val mensaje = if (mensajeInvitacion.isBlank()) url else "${mensajeInvitacion.trim()}\n\n$url"
    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_TEXT, mensaje)
        putExtra(android.content.Intent.EXTRA_SUBJECT, "Inscripción Clase al Volante")
    }
    context.startActivity(
        android.content.Intent.createChooser(intent, "Compartir link de inscripción")
    )
}

/**
 * True si la [consulta] (ya normalizada) aparece en el nombre, teléfono,
 * profesión o categorías del alumno, sin importar tildes ni ñ.
 */
internal fun AlumnoEntity.coincideCon(consulta: String): Boolean =
    coincideBusqueda(consulta, nombre, telefono, profesion, categoriaCarro, categoriaMoto)
