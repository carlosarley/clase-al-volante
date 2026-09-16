package com.carlostamayo.clasealvolante.ui.pagos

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Payments
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.MetodoPago
import com.carlostamayo.clasealvolante.data.local.entity.PagoEntity
import com.carlostamayo.clasealvolante.data.local.relation.PagoConAlumno
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.PagoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val LOCALE_CO = Locale("es", "CO")

/** Alumno activo con saldo pendiente (paquete − pagado). */
data class Deudor(
    val alumno: AlumnoEntity,
    val pagado: Long,
    val saldo: Long
)

class PagosViewModel(
    private val pagoRepo: PagoRepository,
    private val alumnoRepo: AlumnoRepository
) : ViewModel() {

    private val mesActual = MutableStateFlow(YearMonth.now())
    val mes: Flow<YearMonth> = mesActual

    val alumnos: Flow<List<AlumnoEntity>> = alumnoRepo.observarAlumnos()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val pagosDelMes: Flow<List<PagoConAlumno>> =
        mesActual.flatMapLatest { pagoRepo.observarMes(it) }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val totalDelMes: Flow<Long> =
        mesActual.flatMapLatest { pagoRepo.totalMes(it) }

    /** Total del mes anterior al seleccionado, para comparar. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val totalMesAnterior: Flow<Long> =
        mesActual.flatMapLatest { pagoRepo.totalMes(it.minusMonths(1)) }

    /**
     * Alumnos activos con paquete definido y saldo pendiente: valorPaquete
     * menos lo pagado históricamente. Ordenados de mayor a menor deuda.
     */
    val deudores: Flow<List<Deudor>> = kotlinx.coroutines.flow.combine(
        alumnoRepo.observarActivos(),
        pagoRepo.totalesPorAlumno()
    ) { activos, totales ->
        val pagadoPor = totales.associate { it.alumnoId to it.total }
        activos.filter { it.valorPaquete > 0 }
            .map { a ->
                val pagado = pagadoPor[a.id] ?: 0L
                Deudor(a, pagado, (a.valorPaquete - pagado).coerceAtLeast(0))
            }
            .filter { it.saldo > 0 }
            .sortedByDescending { it.saldo }
    }

    /**
     * Alumnos que terminaron su proceso en el mes seleccionado. Se filtra en
     * memoria (no es una lista grande y evita un DAO nuevo): mira el
     * `terminadoAt` y compara con el rango del mes actual.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val terminadosDelMes: Flow<List<AlumnoEntity>> =
        mesActual.flatMapLatest { ym ->
            alumnoRepo.observarTerminados().map { lista ->
                val zona = ZoneId.systemDefault()
                lista.filter { a ->
                    val t = a.terminadoAt ?: return@filter false
                    val mesDe = Instant.ofEpochMilli(t).atZone(zona).let {
                        YearMonth.of(it.year, it.month)
                    }
                    mesDe == ym
                }.sortedByDescending { it.terminadoAt ?: 0L }
            }
        }

    fun mesAnterior() { mesActual.value = mesActual.value.minusMonths(1) }
    fun mesSiguiente() { mesActual.value = mesActual.value.plusMonths(1) }

    fun registrar(alumnoId: Long, monto: Long, concepto: String, metodo: MetodoPago) {
        viewModelScope.launch {
            pagoRepo.guardar(
                PagoEntity(
                    alumnoId = alumnoId,
                    monto = monto,
                    fecha = System.currentTimeMillis(),
                    concepto = concepto,
                    metodo = metodo
                )
            )
        }
    }

    /** Reemplaza los campos editables del pago preservando id, fecha y firebaseId. */
    fun editar(
        original: PagoEntity,
        alumnoId: Long,
        monto: Long,
        concepto: String,
        metodo: MetodoPago
    ) {
        viewModelScope.launch {
            pagoRepo.actualizar(
                original.copy(
                    alumnoId = alumnoId,
                    monto = monto,
                    concepto = concepto,
                    metodo = metodo
                )
            )
        }
    }

    fun eliminar(pago: PagoEntity) {
        viewModelScope.launch { pagoRepo.eliminar(pago) }
    }

    companion object {
        fun factory(pagoRepo: PagoRepository, alumnoRepo: AlumnoRepository) = viewModelFactory {
            initializer { PagosViewModel(pagoRepo, alumnoRepo) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagosScreen(pagoRepo: PagoRepository, alumnoRepo: AlumnoRepository) {
    val vm: PagosViewModel = viewModel(factory = PagosViewModel.factory(pagoRepo, alumnoRepo))
    val mes by vm.mes.collectAsState(initial = YearMonth.now())
    val pagos by vm.pagosDelMes.collectAsState(initial = emptyList())
    val total by vm.totalDelMes.collectAsState(initial = 0L)
    val totalAnterior by vm.totalMesAnterior.collectAsState(initial = 0L)
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())
    val terminados by vm.terminadosDelMes.collectAsState(initial = emptyList())
    val deudores by vm.deudores.collectAsState(initial = emptyList())
    var mostrarDialogo by remember { mutableStateOf(false) }
    // Pago que el usuario tocó para corregir. null = no está editando.
    var pagoAEditar by remember { mutableStateOf<PagoEntity?>(null) }
    var pagoAConfirmarEliminar by remember { mutableStateOf<PagoEntity?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Pagos") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarDialogo = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Registrar pago")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SelectorMes(mes = mes, onAnterior = vm::mesAnterior, onSiguiente = vm::mesSiguiente)
            ResumenMes(total = total, cantidad = pagos.size, totalAnterior = totalAnterior)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pagos.isEmpty()) {
                    item {
                        EmptyState(
                            icono = Icons.Filled.Payments,
                            titulo = "Sin pagos este mes",
                            descripcion = "Toca el botón + para registrar un pago de " +
                                "un alumno. Cambia de mes con las flechas de arriba para " +
                                "ver el histórico.",
                            accion = EmptyStateAccion(
                                texto = "Registrar pago",
                                icono = Icons.Filled.Add,
                                onClick = { mostrarDialogo = true }
                            )
                        )
                    }
                } else {
                    items(pagos, key = { it.pago.id }) { item ->
                        PagoCard(
                            item = item,
                            onClick = { pagoAEditar = item.pago }
                        )
                    }
                }

                if (deudores.isNotEmpty()) {
                    item {
                        Text(
                            "Saldos pendientes",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                        )
                    }
                    items(deudores, key = { "deuda-${it.alumno.id}" }) { d ->
                        DeudorCard(d)
                    }
                }

                if (terminados.isNotEmpty()) {
                    item {
                        Text(
                            "Alumnos terminados este mes",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                        )
                    }
                    items(terminados, key = { "fin-${it.id}" }) { a ->
                        TerminadoCard(a)
                    }
                }
            }
        }
    }

    if (mostrarDialogo) {
        FormularioPagoDialog(
            titulo = "Registrar pago",
            alumnos = alumnos,
            pagoInicial = null,
            onConfirmar = { alumnoId, monto, concepto, metodo ->
                vm.registrar(alumnoId, monto, concepto, metodo)
                mostrarDialogo = false
            },
            onEliminar = null,
            onCancelar = { mostrarDialogo = false }
        )
    }

    pagoAEditar?.let { pago ->
        FormularioPagoDialog(
            titulo = "Editar pago",
            alumnos = alumnos,
            pagoInicial = pago,
            onConfirmar = { alumnoId, monto, concepto, metodo ->
                vm.editar(pago, alumnoId, monto, concepto, metodo)
                pagoAEditar = null
            },
            onEliminar = {
                pagoAConfirmarEliminar = pago
                pagoAEditar = null
            },
            onCancelar = { pagoAEditar = null }
        )
    }

    pagoAConfirmarEliminar?.let { pago ->
        AlertDialog(
            onDismissRequest = { pagoAConfirmarEliminar = null },
            title = { Text("¿Eliminar este pago?") },
            text = {
                Text(
                    "Se borrará el pago de ${formatoCop(pago.monto)}. " +
                        "Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.eliminar(pago)
                    pagoAConfirmarEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { pagoAConfirmarEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SelectorMes(mes: YearMonth, onAnterior: () -> Unit, onSiguiente: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onAnterior) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = "Mes anterior")
        }
        Text(etiquetaMes(mes), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onSiguiente) {
            Icon(Icons.Filled.ChevronRight, contentDescription = "Mes siguiente")
        }
    }
}

@Composable
private fun ResumenMes(total: Long, cantidad: Int, totalAnterior: Long) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Total del mes", style = MaterialTheme.typography.labelLarge)
            Text(formatoCop(total), style = MaterialTheme.typography.headlineSmall)
            Text("$cantidad pago(s)", style = MaterialTheme.typography.bodySmall)
            if (totalAnterior > 0) {
                val delta = total - totalAnterior
                val pct = (delta * 100.0 / totalAnterior).toInt()
                val flecha = if (delta >= 0) "▲" else "▼"
                Text(
                    "Mes anterior: ${formatoCop(totalAnterior)}  ·  $flecha $pct%",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (delta >= 0)
                        androidx.compose.ui.graphics.Color(0xFF1B5E20)
                    else androidx.compose.ui.graphics.Color(0xFFC62828)
                )
            }
        }
    }
}

@Composable
private fun PagoCard(item: PagoConAlumno, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.alumno.nombre, style = MaterialTheme.typography.titleMedium)
                if (item.pago.concepto.isNotBlank()) {
                    Text(item.pago.concepto, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "${formatoFecha(item.pago.fecha)} · ${etiquetaMetodo(item.pago.metodo)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(formatoCop(item.pago.monto), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun DeudorCard(d: Deudor) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.ui.graphics.Color(0xFFFFEBEE)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(d.alumno.nombre, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pagado ${formatoCop(d.pagado)} de ${formatoCop(d.alumno.valorPaquete)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "Debe ${formatoCop(d.saldo)}",
                style = MaterialTheme.typography.titleSmall,
                color = androidx.compose.ui.graphics.Color(0xFFC62828)
            )
        }
    }
}

@Composable
private fun TerminadoCard(alumno: AlumnoEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.ui.graphics.Color(0xFFE8F5E9)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "✅ ${alumno.nombre}",
                    style = MaterialTheme.typography.titleMedium,
                    color = androidx.compose.ui.graphics.Color(0xFF1B5E20)
                )
                val cats = buildList {
                    if (alumno.categoriaCarro.isNotBlank()) add("🚗 ${alumno.categoriaCarro}")
                    if (alumno.categoriaMoto.isNotBlank()) add("🏍 ${alumno.categoriaMoto}")
                }.joinToString("  ·  ")
                if (cats.isNotEmpty()) {
                    Text(cats, style = MaterialTheme.typography.bodySmall)
                }
            }
            alumno.terminadoAt?.let {
                Text(
                    formatoFecha(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color(0xFF1B5E20)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormularioPagoDialog(
    titulo: String,
    alumnos: List<AlumnoEntity>,
    pagoInicial: PagoEntity?,
    onConfirmar: (Long, Long, String, MetodoPago) -> Unit,
    onEliminar: (() -> Unit)?,
    onCancelar: () -> Unit
) {
    // Al abrir el diálogo, si estamos editando, precargamos los campos con los
    // datos actuales del pago (se resuelve el alumno por id).
    var alumnoSel by remember(pagoInicial?.id) {
        mutableStateOf(
            pagoInicial?.let { p -> alumnos.firstOrNull { it.id == p.alumnoId } }
        )
    }
    var montoTexto by remember(pagoInicial?.id) {
        mutableStateOf(pagoInicial?.monto?.toString() ?: "")
    }
    var concepto by remember(pagoInicial?.id) {
        mutableStateOf(pagoInicial?.concepto ?: "")
    }
    var metodo by remember(pagoInicial?.id) {
        mutableStateOf(pagoInicial?.metodo ?: MetodoPago.EFECTIVO)
    }
    var expandido by remember { mutableStateOf(false) }

    val monto = montoTexto.filter { it.isDigit() }.toLongOrNull()
    val valido = alumnoSel != null && monto != null && monto > 0

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expandido,
                    onExpandedChange = { expandido = !expandido }
                ) {
                    OutlinedTextField(
                        value = alumnoSel?.nombre ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Alumno") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandido) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expandido,
                        onDismissRequest = { expandido = false }
                    ) {
                        alumnos.forEach { a ->
                            DropdownMenuItem(
                                text = { Text(a.nombre) },
                                onClick = { alumnoSel = a; expandido = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = montoTexto,
                    onValueChange = { montoTexto = it.filter { c -> c.isDigit() } },
                    label = { Text("Monto (COP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = concepto,
                    onValueChange = { concepto = it },
                    label = { Text("Concepto (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetodoPago.values().forEach { m ->
                        FilterChip(
                            selected = metodo == m,
                            onClick = { metodo = m },
                            label = { Text(etiquetaMetodo(m)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmar(alumnoSel!!.id, monto!!, concepto, metodo) },
                enabled = valido
            ) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (onEliminar != null) {
                    TextButton(
                        onClick = onEliminar,
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) { Text("Eliminar") }
                }
                TextButton(onClick = onCancelar) { Text("Cancelar") }
            }
        }
    )
}

private fun formatoCop(valor: Long): String =
    NumberFormat.getCurrencyInstance(LOCALE_CO).apply { maximumFractionDigits = 0 }.format(valor)

private fun formatoFecha(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd MMM", LOCALE_CO))

private fun etiquetaMes(mes: YearMonth): String {
    val nombre = mes.month.getDisplayName(TextStyle.FULL, LOCALE_CO)
        .replaceFirstChar { it.uppercase(LOCALE_CO) }
    return "$nombre ${mes.year}"
}

private fun etiquetaMetodo(m: MetodoPago): String = when (m) {
    MetodoPago.EFECTIVO -> "Efectivo"
    MetodoPago.TRANSFERENCIA -> "Transferencia"
    MetodoPago.TARJETA -> "Tarjeta"
    MetodoPago.OTRO -> "Otro"
}
