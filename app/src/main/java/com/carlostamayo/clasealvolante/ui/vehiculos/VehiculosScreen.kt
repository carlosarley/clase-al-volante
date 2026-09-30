package com.carlostamayo.clasealvolante.ui.vehiculos

import com.carlostamayo.clasealvolante.ui.common.SelectorCapsula
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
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
fun VehiculosScreen(repo: VehiculoRepository, onVolver: (() -> Unit)? = null) {
    val vm: VehiculosViewModel = viewModel(factory = VehiculosViewModel.factory(repo))
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val vehiculosCargados by vm.vehiculos.collectAsState(initial = null)
    var tipoPestana by rememberSaveable { mutableStateOf(TipoVehiculo.CARRO) }
    var mostrarDialogo by remember { mutableStateOf(false) }
    var aEliminar by remember { mutableStateOf<VehiculoEntity?>(null) }

    PantallaConCabecera(
        titulo = "Mis vehículos",
        tema = TemaCabecera.VEHICULOS,
        navigationIcon = {
            onVolver?.let {
                IconButton(onClick = it) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarDialogo = true }) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = if (tipoPestana == TipoVehiculo.MOTO) "Agregar moto" else "Agregar carro"
                )
            }
        }
    ) { padding ->
        VehiculosContenido(
            tipo = tipoPestana,
            vehiculos = vehiculosCargados,
            onTipo = { tipoPestana = it },
            onAgregar = { mostrarDialogo = true },
            onEliminar = { aEliminar = it },
            modifier = Modifier.fillMaxSize().padding(padding)
        )
    }

    if (mostrarDialogo) {
        NuevoVehiculoDialog(
            tipoInicial = tipoPestana,
            onConfirmar = { placa, tipo ->
                vm.guardar(placa, tipo)
                tipoPestana = tipo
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

/**
 * Pestañas Carro / Moto, el hero del tipo elegido y su lista. Sin estado
 * propio, para poder dibujarla en las capturas.
 */
@Composable
internal fun VehiculosContenido(
    tipo: TipoVehiculo,
    /** Null mientras Room responde. */
    vehiculos: List<VehiculoEntity>?,
    onTipo: (TipoVehiculo) -> Unit,
    onAgregar: () -> Unit,
    onEliminar: (VehiculoEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val esMoto = tipo == TipoVehiculo.MOTO
    val delTipo = vehiculos.orEmpty().filter { it.tipo == tipo }
    Column(modifier) {
        SelectorCapsula(
            opciones = listOf(TipoVehiculo.CARRO, TipoVehiculo.MOTO),
            elegida = tipo,
            onElegir = onTipo,
            texto = { if (it == TipoVehiculo.MOTO) "Moto" else "Carro" },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            icono = { if (it == TipoVehiculo.MOTO) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "hero") {
                HeroVehiculo(tipo, delTipo.size, Modifier.padding(bottom = 8.dp))
            }
            when {
                vehiculos == null -> item(key = "cargando") { ListaCargando() }
                delTipo.isEmpty() -> item(key = "vacio") {
                    EmptyState(
                        icono = if (esMoto) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar,
                        titulo = if (esMoto) "Aún no tienes motos" else "Aún no tienes carros",
                        descripcion = (if (esMoto) "Agrégala para asociarla" else "Agrégalo para asociarlo") +
                            " a las clases y revisar el Pico y Placa desde el inicio.",
                        accion = EmptyStateAccion(
                            texto = if (esMoto) "Agregar moto" else "Agregar carro",
                            icono = Icons.Rounded.Add,
                            onClick = onAgregar
                        )
                    )
                }
                else -> items(delTipo, key = { it.id }) { v -> FilaVehiculo(v, onEliminar) }
            }
        }
    }
}

@Composable
private fun FilaVehiculo(v: VehiculoEntity, onEliminar: (VehiculoEntity) -> Unit) {
    val esMoto = v.tipo == TipoVehiculo.MOTO
    val colores = MaterialTheme.coloresApp
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (esMoto) colores.motoContainer else colores.carroContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (esMoto) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar,
                    contentDescription = null,
                    tint = if (esMoto) colores.onMotoContainer else colores.onCarroContainer
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(v.placa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (esMoto) "Moto" else "Carro",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { onEliminar(v) }) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Eliminar ${v.placa}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NuevoVehiculoDialog(
    tipoInicial: TipoVehiculo,
    onConfirmar: (String, TipoVehiculo) -> Unit,
    onCancelar: () -> Unit
) {
    var placa by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf(tipoInicial) }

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
                            label = { Text(if (t == TipoVehiculo.MOTO) "Moto" else "Carro") }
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
