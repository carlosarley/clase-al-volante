package com.carlostamayo.clasealvolante.ui.vehiculos

import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class VehiculosViewModel(private val repo: VehiculoRepository) : ViewModel() {
    val vehiculos: Flow<List<VehiculoEntity>> = repo.observarVehiculos()

    fun guardar(placa: String, tipo: TipoVehiculo) {
        viewModelScope.launch { repo.guardar(VehiculoEntity(tipo = tipo, placa = placa)) }
    }

    fun eliminar(vehiculo: VehiculoEntity) {
        viewModelScope.launch { repo.eliminar(vehiculo) }
    }

    companion object {
        fun factory(repo: VehiculoRepository) =
            viewModelFactory { initializer { VehiculosViewModel(repo) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehiculosScreen(repo: VehiculoRepository) {
    val vm: VehiculosViewModel = viewModel(factory = VehiculosViewModel.factory(repo))
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val vehiculosCargados by vm.vehiculos.collectAsState(initial = null)
    val vehiculos = vehiculosCargados.orEmpty()
    var mostrarDialogo by remember { mutableStateOf(false) }
    var aEliminar by remember { mutableStateOf<VehiculoEntity?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Vehículos") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarDialogo = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Agregar vehículo")
            }
        }
    ) { padding ->
        if (vehiculosCargados == null) {
            ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
        } else if (vehiculos.isEmpty()) {
            EmptyState(
                modifier = Modifier.fillMaxSize().padding(padding),
                icono = Icons.Filled.DirectionsCar,
                titulo = "Aún no tienes vehículos",
                descripcion = "Agrega tu carro o moto para asociarlo a las clases " +
                    "y revisar el Pico y Placa desde el inicio.",
                accion = EmptyStateAccion(
                    texto = "Agregar vehículo",
                    icono = Icons.Filled.Add,
                    onClick = { mostrarDialogo = true }
                )
            )
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(vehiculos, key = { it.id }) { v ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Placa: ${v.placa}")
                            Text("Tipo: ${v.tipo}")
                        }
                        IconButton(onClick = { aEliminar = v }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Eliminar vehículo",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (mostrarDialogo) {
        NuevoVehiculoDialog(
            onConfirmar = { placa, tipo ->
                vm.guardar(placa, tipo)
                mostrarDialogo = false
            },
            onCancelar = { mostrarDialogo = false }
        )
    }

    aEliminar?.let { v ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { aEliminar = null },
            title = { Text("Eliminar vehículo") },
            text = {
                Text(
                    "¿Eliminar el vehículo ${v.placa}? Las clases ya agendadas con " +
                        "este vehículo quedarán sin vehículo asignado."
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.eliminar(v)
                    aEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { aEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NuevoVehiculoDialog(
    onConfirmar: (String, TipoVehiculo) -> Unit,
    onCancelar: () -> Unit
) {
    var placa by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf(TipoVehiculo.CARRO) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Nuevo vehículo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = placa,
                    onValueChange = { placa = it.uppercase() },
                    label = { Text("Placa (ej. ABC123)") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoVehiculo.values().forEach { t ->
                        FilterChip(
                            selected = tipo == t,
                            onClick = { tipo = t },
                            label = { Text(t.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmar(placa, tipo) },
                enabled = placa.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}
