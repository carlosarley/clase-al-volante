package com.carlostamayo.clasealvolante.ui.pagos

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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.carlostamayo.clasealvolante.ui.common.DialogoFormulario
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FormularioPagoDialog(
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

    // Formulario ancho (no AlertDialog): en la columna angosta del
    // AlertDialog los chips del método no cabían y "Tarjeta" quedaba cortado.
    DialogoFormulario(
        titulo = titulo,
        icono = Icons.Rounded.Payments,
        onCerrar = onCancelar,
        acciones = {
            if (onEliminar != null) {
                TextButton(
                    onClick = onEliminar,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Eliminar") }
                Spacer(Modifier.weight(1f))
            }
            TextButton(onClick = onCancelar) { Text("Cancelar") }
            Button(
                onClick = { onConfirmar(alumnoSel!!.id, monto!!, concepto, metodo) },
                enabled = valido
            ) { Text("Guardar") }
        }
    ) {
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

            // Método de a dos por fila, todos del mismo ancho: así ninguno
            // se sale del borde por largo que sea el nombre.
            Text("Método de pago", style = MaterialTheme.typography.labelLarge)
            MetodoPago.entries.chunked(2).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { m ->
                        FilterChip(
                            selected = metodo == m,
                            onClick = { metodo = m },
                            leadingIcon = {
                                Icon(
                                    iconoMetodo(m),
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                )
                            },
                            label = {
                                Text(
                                    etiquetaMetodo(m),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun iconoMetodo(m: MetodoPago): ImageVector = when (m) {
    MetodoPago.EFECTIVO -> Icons.Rounded.Payments
    MetodoPago.TRANSFERENCIA -> Icons.Rounded.AccountBalance
    MetodoPago.TARJETA -> Icons.Rounded.CreditCard
    MetodoPago.OTRO -> Icons.Rounded.MoreHoriz
}
