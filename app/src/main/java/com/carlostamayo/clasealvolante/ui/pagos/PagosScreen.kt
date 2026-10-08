package com.carlostamayo.clasealvolante.ui.pagos

import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.LinearProgressIndicator
import com.carlostamayo.clasealvolante.domain.cuenta.SaldoDinero
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import com.carlostamayo.clasealvolante.domain.cuenta.Deudor
import com.carlostamayo.clasealvolante.domain.cuenta.CuentaAlumno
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Payments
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

internal val LOCALE_CO = Locale("es", "CO")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagosScreen(pagoRepo: PagoRepository, alumnoRepo: AlumnoRepository) {
    val vm: PagosViewModel = viewModel(factory = PagosViewModel.factory(pagoRepo, alumnoRepo))
    val mes by vm.mes.collectAsState(initial = YearMonth.now())
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val pagosCargados by vm.pagosDelMes.collectAsState(initial = null)
    val pagos = pagosCargados.orEmpty()
    val total by vm.totalDelMes.collectAsState(initial = 0L)
    val totalAnterior by vm.totalMesAnterior.collectAsState(initial = 0L)
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())
    val terminados by vm.terminadosDelMes.collectAsState(initial = emptyList())
    val deudores by vm.deudores.collectAsState(initial = emptyList())
    var mostrarDialogo by remember { mutableStateOf(false) }
    // Pago que el usuario tocó para corregir. null = no está editando.
    var pagoAEditar by remember { mutableStateOf<PagoEntity?>(null) }
    var pagoAConfirmarEliminar by remember { mutableStateOf<PagoEntity?>(null) }

    PantallaConCabecera(
        titulo = "Pagos",
        tema = TemaCabecera.PAGOS,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { mostrarDialogo = true },
                modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.PAGOS_REGISTRAR)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Registrar pago")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.PAGOS_MES)) {
                SelectorMes(mes = mes, onAnterior = vm::mesAnterior, onSiguiente = vm::mesSiguiente)
            }
            Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.PAGOS_RESUMEN)) {
                ResumenMes(total = total, cantidad = pagos.size, totalAnterior = totalAnterior)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pagosCargados == null) {
                    item { ListaCargando(filas = 3) }
                } else if (pagos.isEmpty()) {
                    item {
                        EmptyState(
                            icono = Icons.Rounded.Payments,
                            titulo = "Sin pagos este mes",
                            descripcion = "Toca el botón + para registrar un pago de " +
                                "un alumno. Cambia de mes con las flechas de arriba para " +
                                "ver el histórico.",
                            accion = EmptyStateAccion(
                                texto = "Registrar pago",
                                icono = Icons.Rounded.Add,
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
internal fun SelectorMes(mes: YearMonth, onAnterior: () -> Unit, onSiguiente: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onAnterior) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mes anterior")
        }
        Text(etiquetaMes(mes), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onSiguiente) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Mes siguiente")
        }
    }
}

@Composable
internal fun ResumenMes(total: Long, cantidad: Int, totalAnterior: Long) {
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
                    color = if (delta >= 0) MaterialTheme.coloresApp.exito
                    else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
internal fun PagoCard(item: PagoConAlumno, onClick: () -> Unit) {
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
internal fun DeudorCard(d: Deudor) {
    val dinero = SaldoDinero(d.alumno.valorPaquete, d.pagado)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    d.alumno.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "Debe ${formatoCop(d.saldo)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { dinero.fraccionPagada },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MaterialTheme.coloresApp.exito,
                trackColor = MaterialTheme.coloresApp.exitoContainer,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {}
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Pagado ${formatoCop(d.pagado)} de ${formatoCop(d.alumno.valorPaquete)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun TerminadoCard(alumno: AlumnoEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                    color = MaterialTheme.coloresApp.exito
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
                    color = MaterialTheme.coloresApp.exito
                )
            }
        }
    }
}

internal fun formatoCop(valor: Long): String =
    NumberFormat.getCurrencyInstance(LOCALE_CO).apply { maximumFractionDigits = 0 }.format(valor)

internal fun formatoFecha(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd MMM", LOCALE_CO))

internal fun etiquetaMes(mes: YearMonth): String {
    val nombre = mes.month.getDisplayName(TextStyle.FULL, LOCALE_CO)
        .replaceFirstChar { it.uppercase(LOCALE_CO) }
    return "$nombre ${mes.year}"
}

internal fun etiquetaMetodo(m: MetodoPago): String = when (m) {
    MetodoPago.EFECTIVO -> "Efectivo"
    MetodoPago.TRANSFERENCIA -> "Transferencia"
    MetodoPago.TARJETA -> "Tarjeta"
    MetodoPago.OTRO -> "Otro"
}
