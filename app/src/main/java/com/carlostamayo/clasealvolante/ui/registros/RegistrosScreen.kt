package com.carlostamayo.clasealvolante.ui.registros

import com.carlostamayo.clasealvolante.ui.common.SelectorCapsula
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.RegistroFotoRepository
import com.carlostamayo.clasealvolante.util.coincideBusqueda
import com.carlostamayo.clasealvolante.util.normalizarBusqueda
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private enum class PestanaRegistros(val titulo: String) {
    ALUMNOS("Alumnos"),
    PROFESORES("Profesores")
}

class RegistrosViewModel(
    private val alumnoRepo: AlumnoRepository,
    private val fotoRepo: RegistroFotoRepository
) : ViewModel() {
    val alumnos: Flow<List<AlumnoEntity>> = alumnoRepo.observarAlumnos()
    val profesores: Flow<List<AlumnoEntity>> = alumnoRepo.observarProfesores()

    fun conteoFotos(alumnoId: Long): Flow<Int> = fotoRepo.contarFotos(alumnoId)

    fun crearProfesor(nombre: String) {
        viewModelScope.launch { alumnoRepo.guardarProfesor(nombre) }
    }

    fun renombrarProfesor(profesor: AlumnoEntity, nuevoNombre: String) {
        viewModelScope.launch { alumnoRepo.renombrarProfesor(profesor, nuevoNombre) }
    }

    fun eliminarProfesor(profesor: AlumnoEntity) {
        viewModelScope.launch { alumnoRepo.eliminar(profesor) }
    }

    companion object {
        fun factory(a: AlumnoRepository, f: RegistroFotoRepository) = viewModelFactory {
            initializer { RegistrosViewModel(a, f) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrosScreen(
    alumnoRepo: AlumnoRepository,
    fotoRepo: RegistroFotoRepository,
    onAbrirAlumno: (Long) -> Unit,
    onVolver: () -> Unit
) {
    val vm: RegistrosViewModel = viewModel(factory = RegistrosViewModel.factory(alumnoRepo, fotoRepo))
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())
    val profesores by vm.profesores.collectAsState(initial = emptyList())
    var consulta by remember { mutableStateOf("") }
    var pestana by remember { mutableStateOf(PestanaRegistros.ALUMNOS) }
    var mostrarNuevoProfesor by remember { mutableStateOf(false) }
    var profesorAEditar by remember { mutableStateOf<AlumnoEntity?>(null) }
    var profesorAEliminar by remember { mutableStateOf<AlumnoEntity?>(null) }

    fun aplicarFiltro(lista: List<AlumnoEntity>): List<AlumnoEntity> {
        if (consulta.isBlank()) return lista
        val q = consulta.normalizarBusqueda()
        return lista.filter { coincideBusqueda(q, it.nombre) }
    }

    val alumnosFiltrados = remember(alumnos, consulta) { aplicarFiltro(alumnos) }
    val profesoresFiltrados = remember(profesores, consulta) { aplicarFiltro(profesores) }
    val enProceso = remember(alumnosFiltrados) { alumnosFiltrados.filter { !it.terminado } }
    val terminados = remember(alumnosFiltrados) { alumnosFiltrados.filter { it.terminado } }

    PantallaConCabecera(
        titulo = "Registros",
        tema = TemaCabecera.REGISTROS,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
            }
        },
        floatingActionButton = {
            if (pestana == PestanaRegistros.PROFESORES) {
                ExtendedFloatingActionButton(
                    onClick = { mostrarNuevoProfesor = true },
                    icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                    text = { Text("Agregar profesor") }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SelectorCapsula(
                opciones = PestanaRegistros.entries,
                elegida = pestana,
                onElegir = { pestana = it },
                texto = { p ->
                    val conteo = when (p) {
                        PestanaRegistros.ALUMNOS -> alumnos.size
                        PestanaRegistros.PROFESORES -> profesores.size
                    }
                    "${p.titulo} · $conteo"
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )

            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                OutlinedTextField(
                    value = consulta,
                    onValueChange = { consulta = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            if (pestana == PestanaRegistros.ALUMNOS) "Buscar alumno"
                            else "Buscar profesor"
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (consulta.isNotEmpty()) {
                            IconButton(onClick = { consulta = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    }
                )

                Text(
                    "Hasta 6 fotos por persona en la calidad original de la cámara.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                )

                when (pestana) {
                    PestanaRegistros.ALUMNOS -> ListaAlumnos(
                        enProceso = enProceso,
                        terminados = terminados,
                        consultaVacia = consulta.isBlank(),
                        consulta = consulta,
                        conteoFotos = { id -> vm.conteoFotos(id) },
                        onAbrirAlumno = onAbrirAlumno
                    )
                    PestanaRegistros.PROFESORES -> ListaProfesores(
                        profesores = profesoresFiltrados,
                        consultaVacia = consulta.isBlank(),
                        consulta = consulta,
                        conteoFotos = { id -> vm.conteoFotos(id) },
                        onAbrirProfesor = onAbrirAlumno,
                        onEditar = { profesorAEditar = it },
                        onEliminar = { profesorAEliminar = it }
                    )
                }
            }
        }
    }

    if (mostrarNuevoProfesor) {
        NombreProfesorDialog(
            titulo = "Nuevo profesor",
            nombreInicial = "",
            onConfirmar = { nombre ->
                vm.crearProfesor(nombre)
                mostrarNuevoProfesor = false
            },
            onCancelar = { mostrarNuevoProfesor = false }
        )
    }

    profesorAEditar?.let { profesor ->
        NombreProfesorDialog(
            titulo = "Editar profesor",
            nombreInicial = profesor.nombre,
            onConfirmar = { nuevo ->
                vm.renombrarProfesor(profesor, nuevo)
                profesorAEditar = null
            },
            onCancelar = { profesorAEditar = null }
        )
    }

    profesorAEliminar?.let { profesor ->
        AlertDialog(
            onDismissRequest = { profesorAEliminar = null },
            title = { Text("¿Eliminar a ${profesor.nombre}?") },
            text = {
                Text(
                    "Se borrarán sus fotos del dispositivo y de la nube. " +
                        "No se puede deshacer."
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.eliminarProfesor(profesor)
                    profesorAEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { profesorAEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun ListaAlumnos(
    enProceso: List<AlumnoEntity>,
    terminados: List<AlumnoEntity>,
    consultaVacia: Boolean,
    consulta: String,
    conteoFotos: (Long) -> Flow<Int>,
    onAbrirAlumno: (Long) -> Unit
) {
    if (enProceso.isEmpty() && terminados.isEmpty()) {
        Text(
            if (consultaVacia) "Aún no hay alumnos."
            else "Ningún alumno coincide con \"$consulta\".",
            modifier = Modifier.padding(top = 16.dp)
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (enProceso.isNotEmpty()) {
            item(key = "header-en-proceso") {
                SeccionHeader("En proceso", enProceso.size)
            }
            items(enProceso, key = { "activo-${it.id}" }) { alumno ->
                AlumnoRegistroCard(
                    alumno = alumno,
                    conteoFlow = conteoFotos(alumno.id),
                    onClick = { onAbrirAlumno(alumno.id) }
                )
            }
        }
        if (terminados.isNotEmpty()) {
            item(key = "header-terminados") {
                SeccionHeader("Alumnos terminados", terminados.size)
            }
            items(terminados, key = { "terminado-${it.id}" }) { alumno ->
                AlumnoRegistroCard(
                    alumno = alumno,
                    conteoFlow = conteoFotos(alumno.id),
                    onClick = { onAbrirAlumno(alumno.id) }
                )
            }
        }
    }
}

@Composable
private fun ListaProfesores(
    profesores: List<AlumnoEntity>,
    consultaVacia: Boolean,
    consulta: String,
    conteoFotos: (Long) -> Flow<Int>,
    onAbrirProfesor: (Long) -> Unit,
    onEditar: (AlumnoEntity) -> Unit,
    onEliminar: (AlumnoEntity) -> Unit
) {
    if (profesores.isEmpty()) {
        Text(
            if (consultaVacia)
                "Aún no hay profesores. Toca \"Agregar profesor\" para registrar uno."
            else
                "Ningún profesor coincide con \"$consulta\".",
            modifier = Modifier.padding(top = 16.dp)
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(profesores, key = { "profesor-${it.id}" }) { profesor ->
            ProfesorRegistroCard(
                profesor = profesor,
                conteoFlow = conteoFotos(profesor.id),
                onClick = { onAbrirProfesor(profesor.id) },
                onEditar = { onEditar(profesor) },
                onEliminar = { onEliminar(profesor) }
            )
        }
    }
}

@Composable
private fun AlumnoRegistroCard(
    alumno: AlumnoEntity,
    conteoFlow: Flow<Int>,
    onClick: () -> Unit
) {
    val conteo by conteoFlow.collectAsState(initial = 0)
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    alumno.nombre,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    if (alumno.terminado) "✅ Terminó" else "En proceso",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                Text("  $conteo / 6", modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun ProfesorRegistroCard(
    profesor: AlumnoEntity,
    conteoFlow: Flow<Int>,
    onClick: () -> Unit,
    onEditar: () -> Unit,
    onEliminar: () -> Unit
) {
    val conteo by conteoFlow.collectAsState(initial = 0)
    var menuAbierto by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    profesor.nombre,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "👨‍🏫 Profesor",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                Text("  $conteo / 6", modifier = Modifier.padding(start = 4.dp))
                IconButton(onClick = { menuAbierto = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Opciones del profesor")
                }
                DropdownMenu(
                    expanded = menuAbierto,
                    onDismissRequest = { menuAbierto = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Renombrar") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuAbierto = false
                            onEditar()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar") },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                        onClick = {
                            menuAbierto = false
                            onEliminar()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SeccionHeader(titulo: String, conteo: Int) {
    Text(
        "$titulo · $conteo",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun NombreProfesorDialog(
    titulo: String,
    nombreInicial: String,
    onConfirmar: (String) -> Unit,
    onCancelar: () -> Unit
) {
    var nombre by remember { mutableStateOf(nombreInicial) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            Column {
                Text(
                    "Los profesores solo se identifican por nombre. " +
                        "No se les agendan clases ni se guarda dirección.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre del profesor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmar(nombre.trim()) },
                enabled = nombre.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}
