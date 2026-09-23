package com.carlostamayo.clasealvolante.ui.alumnos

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TwoWheeler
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

/** Datos editables del alumno en el formulario. */
data class DatosAlumno(
    val nombre: String = "",
    val telefono: String = "",
    val direccion: String = "",
    val profesion: String = "",
    val categoriaCarro: String = "",
    val categoriaMoto: String = "",
    val modalidad: ModalidadAlumno = ModalidadAlumno.NORMAL,
    val notas: String = "",
    val clasesPreviasCarro: Int = 0,
    val clasesPreviasMoto: Int = 0,
    val clasesAsignadasCarro: Int = 0,
    val clasesAsignadasMoto: Int = 0,
    val valorPaquete: Long = 0,
)

/** Pestañas disponibles en la pantalla de Alumnos. */
private enum class FiltroTipo(val titulo: String) {
    TODOS("Todos"),
    CARRO("Carro"),
    MOTO("Moto"),
    TERMINADOS("Terminados")
}

class AlumnosViewModel(private val repo: AlumnoRepository) : ViewModel() {
    val alumnos: Flow<List<AlumnoEntity>> = repo.observarActivos()
    val terminados: Flow<List<AlumnoEntity>> = repo.observarTerminados()
    fun clasesPorTipo(alumnoId: Long): Flow<com.carlostamayo.clasealvolante.data.repository.ConteoClases> =
        repo.clasesPorTipo(alumnoId)

    fun guardar(datos: DatosAlumno) {
        viewModelScope.launch {
            repo.guardar(
                AlumnoEntity(
                    nombre = datos.nombre, telefono = datos.telefono,
                    direccion = datos.direccion, profesion = datos.profesion,
                    categoriaCarro = datos.categoriaCarro,
                    categoriaMoto = datos.categoriaMoto,
                    modalidad = datos.modalidad,
                    notas = datos.notas,
                    clasesPreviasCarro = datos.clasesPreviasCarro,
                    clasesPreviasMoto = datos.clasesPreviasMoto,
                    clasesAsignadasCarro = datos.clasesAsignadasCarro,
                    clasesAsignadasMoto = datos.clasesAsignadasMoto,
                    valorPaquete = datos.valorPaquete
                )
            )
        }
    }

    fun actualizar(actual: AlumnoEntity, datos: DatosAlumno) {
        viewModelScope.launch {
            repo.actualizar(
                actual.copy(
                    nombre = datos.nombre, telefono = datos.telefono,
                    direccion = datos.direccion, profesion = datos.profesion,
                    categoriaCarro = datos.categoriaCarro,
                    categoriaMoto = datos.categoriaMoto,
                    modalidad = datos.modalidad,
                    notas = datos.notas,
                    clasesPreviasCarro = datos.clasesPreviasCarro,
                    clasesPreviasMoto = datos.clasesPreviasMoto,
                    clasesAsignadasCarro = datos.clasesAsignadasCarro,
                    clasesAsignadasMoto = datos.clasesAsignadasMoto,
                    valorPaquete = datos.valorPaquete
                )
            )
        }
    }

    fun marcarTerminado(alumno: AlumnoEntity, terminado: Boolean) {
        viewModelScope.launch { repo.marcarTerminado(alumno, terminado) }
    }

    fun eliminar(alumno: AlumnoEntity) {
        viewModelScope.launch { repo.eliminar(alumno) }
    }

    companion object {
        fun factory(repo: AlumnoRepository) = viewModelFactory {
            initializer { AlumnosViewModel(repo) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlumnosScreen(
    repo: AlumnoRepository,
    configRepo: com.carlostamayo.clasealvolante.data.repository.ConfiguracionRepository,
    onVerHistorial: (Long) -> Unit,
    prefsContacto: PreferenciasContacto,
    /** Ciudad del instructor: se le agrega a la dirección al abrir el mapa. */
    ciudad: String = ""
) {
    val vm: AlumnosViewModel = viewModel(factory = AlumnosViewModel.factory(repo))
    val contacto = rememberContactoLauncher(prefsContacto, ciudad)
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())
    val terminados by vm.terminados.collectAsState(initial = emptyList())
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

    Scaffold(
        topBar = { TopAppBar(title = { Text("Alumnos") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarNuevo = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Agregar alumno")
            }
        }
    ) { padding ->
        if (alumnos.isEmpty() && terminados.isEmpty()) {
            EmptyState(
                modifier = Modifier.fillMaxSize().padding(padding),
                icono = Icons.Filled.People,
                titulo = "Aún no tienes alumnos",
                descripcion = "Agrega tu primer alumno o comparte el link de " +
                    "inscripción para que se registre desde el celular.",
                accion = EmptyStateAccion(
                    texto = "Agregar alumno",
                    icono = Icons.Filled.Add,
                    onClick = { mostrarNuevo = true }
                )
            )
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            TabRow(selectedTabIndex = filtro.ordinal) {
                FiltroTipo.entries.forEachIndexed { idx, t ->
                    Tab(
                        selected = filtro.ordinal == idx,
                        onClick = { filtro = t },
                        text = { Text(t.titulo) },
                        icon = {
                            when (t) {
                                FiltroTipo.TODOS -> Icon(Icons.Filled.People, contentDescription = null)
                                FiltroTipo.CARRO -> Icon(Icons.Filled.DirectionsCar, contentDescription = null)
                                FiltroTipo.MOTO -> Icon(Icons.Filled.TwoWheeler, contentDescription = null)
                                FiltroTipo.TERMINADOS -> Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = consulta,
                onValueChange = { consulta = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Buscar por nombre, teléfono, profesión o categoría") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (consulta.isNotEmpty()) {
                        IconButton(onClick = { consulta = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Limpiar búsqueda")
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
                            "refuerzo. Las fotos se borraron al cerrar el proceso.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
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

    val mensajeInvitacion by configRepo.observarMensajeInvitacion().collectAsState(
        initial = com.carlostamayo.clasealvolante.data.repository
            .ConfiguracionRepository.MENSAJE_INVITACION_POR_DEFECTO
    )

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
private fun coincideTipo(alumno: AlumnoEntity, tipo: TipoVehiculo): Boolean {
    return when (tipo) {
        TipoVehiculo.CARRO ->
            (alumno.categoriaCarro.isNotBlank()) ||
                (alumno.categoriaMoto.isBlank() && alumno.clasesAsignadasCarro > 0)
        TipoVehiculo.MOTO ->
            (alumno.categoriaMoto.isNotBlank()) ||
                (alumno.categoriaCarro.isBlank() && alumno.clasesAsignadasMoto > 0)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlumnoCard(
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
                            ModalidadAlumno.REFUERZO -> ModalidadChip("Refuerzo", Color(0xFFFFF59D), Color(0xFF6D4C00))
                            ModalidadAlumno.RECATEGORIZACION -> {
                                ModalidadChip("Recat.", Color(0xFFE1BEE7), Color(0xFF4A148C))
                                EtapaChip(estado.etiqueta, estado.color)
                            }
                            ModalidadAlumno.NORMAL -> EtapaChip(estado.etiqueta, estado.color)
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEditar) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar alumno")
                    }
                    IconButton(onClick = { menuAbierto = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones")
                    }
                    DropdownMenu(
                        expanded = menuAbierto,
                        onDismissRequest = { menuAbierto = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Marcar como terminó") },
                            leadingIcon = {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            },
                            onClick = {
                                menuAbierto = false
                                onMarcarTerminado()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar") },
                            leadingIcon = {
                                Icon(Icons.Filled.Delete, contentDescription = null)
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
                    Icon(Icons.Filled.Call, contentDescription = "Llamar")
                }
                FilledIconButton(onClick = { contacto.whatsApp(alumno.telefono) }) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "WhatsApp")
                }
                FilledIconButton(onClick = { contacto.mapas(alumno.direccion) }) {
                    Icon(Icons.Filled.Navigation, contentDescription = "Abrir en mapa")
                }
                FilledIconButton(onClick = onVerHistorial) {
                    Icon(Icons.Filled.History, contentDescription = "Ver historial")
                }
            }
        }
    }
}

@Composable
private fun CategoriaChip(categoria: String, tipo: TipoVehiculo) {
    val container = when (tipo) {
        TipoVehiculo.MOTO -> Color(0xFFFFE0B2)
        TipoVehiculo.CARRO -> Color(0xFFC5CAE9)
    }
    val onContainer = when (tipo) {
        TipoVehiculo.MOTO -> Color(0xFF5D4037)
        TipoVehiculo.CARRO -> Color(0xFF1A237E)
    }
    AssistChip(
        onClick = {},
        label = { Text(categoria, fontWeight = FontWeight.SemiBold) },
        leadingIcon = {
            val icono = if (tipo == TipoVehiculo.MOTO) Icons.Filled.TwoWheeler
            else Icons.Filled.DirectionsCar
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
private fun ModalidadChip(texto: String, container: Color, onContainer: Color) {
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
private fun EtapaChip(texto: String, color: Color) {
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
private fun BarraProgresoEtapa(fraccion: Float, color: Color, etiqueta: String) {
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FormularioAlumnoDialog(
    titulo: String,
    inicial: AlumnoEntity?,
    mensajeInvitacion: String,
    onConfirmar: (DatosAlumno) -> Unit,
    onCancelar: () -> Unit
) {
    var nombre by remember { mutableStateOf(inicial?.nombre.orEmpty()) }
    var telefono by remember { mutableStateOf(inicial?.telefono.orEmpty()) }
    var direccion by remember { mutableStateOf(inicial?.direccion.orEmpty()) }
    var profesion by remember { mutableStateOf(inicial?.profesion.orEmpty()) }
    var categoriaCarro by remember { mutableStateOf(inicial?.categoriaCarro.orEmpty()) }
    var categoriaMoto by remember { mutableStateOf(inicial?.categoriaMoto.orEmpty()) }
    var modalidad by remember {
        mutableStateOf(inicial?.modalidad ?: ModalidadAlumno.NORMAL)
    }
    var notas by remember { mutableStateOf(inicial?.notas.orEmpty()) }
    val context = LocalContext.current
    var previasCarroTxt by remember {
        mutableStateOf((inicial?.clasesPreviasCarro ?: 0).toString())
    }
    var previasMotoTxt by remember {
        mutableStateOf((inicial?.clasesPreviasMoto ?: 0).toString())
    }
    var asignadasCarroTxt by remember {
        mutableStateOf((inicial?.clasesAsignadasCarro ?: 0).toString())
    }
    var asignadasMotoTxt by remember {
        mutableStateOf((inicial?.clasesAsignadasMoto ?: 0).toString())
    }
    var valorPaqueteTxt by remember {
        mutableStateOf(
            (inicial?.valorPaquete ?: 0L).let { if (it == 0L) "" else it.toString() }
        )
    }

    DialogoFormulario(
        titulo = titulo,
        subtitulo = if (inicial == null) {
            "Solo el nombre es obligatorio; el resto lo puedes completar después."
        } else {
            inicial.nombre
        },
        icono = Icons.Filled.Person,
        onCerrar = onCancelar,
        acciones = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
            Button(
                onClick = {
                    onConfirmar(
                        DatosAlumno(
                            nombre = nombre.trim(),
                            telefono = telefono.trim(),
                            direccion = DireccionColombia.normalizar(direccion),
                            profesion = profesion.trim(),
                            categoriaCarro = categoriaCarro.trim().uppercase(),
                            categoriaMoto = categoriaMoto.trim().uppercase(),
                            modalidad = modalidad,
                            notas = notas.trim(),
                            clasesPreviasCarro = previasCarroTxt.toIntOrNull() ?: 0,
                            clasesPreviasMoto = previasMotoTxt.toIntOrNull() ?: 0,
                            clasesAsignadasCarro = asignadasCarroTxt.toIntOrNull() ?: 0,
                            clasesAsignadasMoto = asignadasMotoTxt.toIntOrNull() ?: 0,
                            valorPaquete = valorPaqueteTxt.toLongOrNull() ?: 0L
                        )
                    )
                },
                enabled = nombre.isNotBlank()
            ) { Text("Guardar") }
        }
    ) {
        if (inicial == null) {
            // Solo al crear: ofrecer compartir un link para que el alumno se
            // inscriba solo desde el navegador (sin app).
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "¿Mejor que él llene sus datos?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Te llega una solicitud cuando llene el formulario; " +
                            "tú la apruebas desde \"Solicitudes\".",
                        style = MaterialTheme.typography.bodySmall
                    )
                    FilledTonalButton(
                        onClick = { compartirLinkInscripcion(context, mensajeInvitacion) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Compartir link de inscripción")
                    }
                }
            }
        }

        SeccionFormulario("Datos personales", Icons.Filled.Person) {
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre completo") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = telefono,
                onValueChange = { telefono = it },
                label = { Text("Teléfono") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                ),
                modifier = Modifier.fillMaxWidth()
            )
                // La dirección se guarda en el formato estándar (ver
                // DireccionColombia): así Waze y Google Maps la encuentran sin
                // importar cómo la escribió el alumno.
            OutlinedTextField(
                value = direccion,
                onValueChange = { direccion = it },
                label = { Text("Dirección") },
                leadingIcon = { Icon(Icons.Filled.Place, contentDescription = null) },
                placeholder = { Text(DireccionColombia.EJEMPLO) },
                supportingText = {
                    val pista = DireccionColombia.pista(direccion)
                    val estandar = DireccionColombia.normalizar(direccion)
                    when {
                        pista != null -> Text(pista)
                        estandar != direccion.trim() && estandar.isNotBlank() ->
                            Text("Se guardará como: $estandar")
                        else -> {}
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = profesion,
                onValueChange = { profesion = it },
                label = { Text("Profesión u ocupación") },
                leadingIcon = { Icon(Icons.Filled.Work, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SeccionFormulario("Proceso del alumno", Icons.Filled.School) {
            Text(
                "Modalidad",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    androidx.compose.material3.FilterChip(
                        selected = modalidad == ModalidadAlumno.NORMAL,
                        onClick = { modalidad = ModalidadAlumno.NORMAL },
                        label = { Text("Normal") }
                    )
                    androidx.compose.material3.FilterChip(
                        selected = modalidad == ModalidadAlumno.REFUERZO,
                        onClick = { modalidad = ModalidadAlumno.REFUERZO },
                        label = { Text("Refuerzo") }
                    )
                    androidx.compose.material3.FilterChip(
                        selected = modalidad == ModalidadAlumno.RECATEGORIZACION,
                        onClick = { modalidad = ModalidadAlumno.RECATEGORIZACION },
                        label = { Text("Recategorización") }
                    )
                }
            Text(
                "Categorías de licencia (puede tener una de cada tipo)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SelectorCategoria(
                titulo = "Categoría Carro",
                seleccionada = categoriaCarro,
                opciones = CATEGORIAS_CARRO,
                tipo = TipoVehiculo.CARRO,
                onCambio = { categoriaCarro = it }
            )
            SelectorCategoria(
                titulo = "Categoría Moto",
                seleccionada = categoriaMoto,
                opciones = CATEGORIAS_MOTO,
                tipo = TipoVehiculo.MOTO,
                onCambio = { categoriaMoto = it }
            )
        }

        SeccionFormulario("Paquete y clases", Icons.Filled.Payments) {
            Text(
                "Clases asignadas (paquete pagado total)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = asignadasCarroTxt,
                        onValueChange = { asignadasCarroTxt = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("🚗 Carro") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = asignadasMotoTxt,
                        onValueChange = { asignadasMotoTxt = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("🏍 Moto") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = valorPaqueteTxt,
                    onValueChange = { valorPaqueteTxt = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("Valor del paquete (COP)") },
                    supportingText = {
                        Text("Se cruza con Pagos para calcular el saldo pendiente.")
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            Text(
                "Clases previas (tomadas antes de usar la app)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = previasCarroTxt,
                        onValueChange = { previasCarroTxt = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("🚗 Carro") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = previasMotoTxt,
                        onValueChange = { previasMotoTxt = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("🏍 Moto") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
        }

        SeccionFormulario("Notas", Icons.Filled.StickyNote2) {
            OutlinedTextField(
                value = notas,
                onValueChange = { notas = it },
                label = { Text("Lo que quieras recordar de este alumno") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorCategoria(
    titulo: String,
    seleccionada: String,
    opciones: List<String>,
    tipo: TipoVehiculo,
    onCambio: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    val icono = if (tipo == TipoVehiculo.MOTO) Icons.Filled.TwoWheeler
    else Icons.Filled.DirectionsCar
    ExposedDropdownMenuBox(
        expanded = expandido,
        onExpandedChange = { expandido = !expandido }
    ) {
        OutlinedTextField(
            value = seleccionada,
            onValueChange = {},
            readOnly = true,
            label = { Text(titulo) },
            leadingIcon = { Icon(icono, contentDescription = null) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandido)
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false }
        ) {
            DropdownMenuItem(
                text = { Text("(Sin categoría)") },
                onClick = {
                    onCambio("")
                    expandido = false
                }
            )
            opciones.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    leadingIcon = { Icon(icono, contentDescription = null) },
                    onClick = {
                        onCambio(cat)
                        expandido = false
                    }
                )
            }
        }
    }
}

/**
 * Comparte por WhatsApp/SMS/etc. el link del formulario web público de
 * inscripción, llevando el UID del instructor para que la solicitud
 * resultante se asocie a él. El texto del mensaje es editable desde
 * "Mi cuenta"; el link se agrega siempre al final. Si no hay usuario
 * autenticado en Firebase, muestra un Toast.
 */
private fun compartirLinkInscripcion(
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
    val mensaje = "${mensajeInvitacion.trim()}\n\n$url"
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
 * Tarjeta resumida de un alumno que ya terminó su proceso. Mantiene los datos
 * útiles para contactarlo y reactivarlo si pide clases de refuerzo, sin las
 * fotos (que se borran al cerrar el proceso). Tocarla abre el detalle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlumnoTerminadoCard(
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
                ) { Icon(Icons.Filled.Call, contentDescription = "Llamar") }
                FilledIconButton(
                    onClick = { contacto.whatsApp(alumno.telefono) }
                ) { Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "WhatsApp") }
                if (alumno.direccion.isNotBlank()) {
                    FilledIconButton(
                        onClick = { contacto.mapas(alumno.direccion) }
                    ) { Icon(Icons.Filled.Navigation, contentDescription = "Abrir en mapa") }
                }
            }
        }
    }
}

private fun tiempoRelativoTerminado(deltaMs: Long): String = when {
    deltaMs < 60_000 -> "Hace un momento"
    deltaMs < 3_600_000 -> "Hace ${deltaMs / 60_000} min"
    deltaMs < 86_400_000 -> "Hace ${deltaMs / 3_600_000} h"
    else -> "Hace ${deltaMs / 86_400_000} d"
}

/**
 * True si la [consulta] (ya normalizada) aparece en el nombre, teléfono,
 * profesión o categorías del alumno, sin importar tildes ni ñ.
 */
private fun AlumnoEntity.coincideCon(consulta: String): Boolean =
    coincideBusqueda(consulta, nombre, telefono, profesion, categoriaCarro, categoriaMoto)
