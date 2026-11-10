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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FormularioAlumnoDialog(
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
    var cedula by remember { mutableStateOf(inicial?.cedula.orEmpty()) }
    var fechaExpedicion by remember { mutableStateOf(inicial?.fechaExpedicion.orEmpty()) }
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
        icono = Icons.Rounded.Person,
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
                            cedula = cedula.trim(),
                            fechaExpedicion = fechaExpedicion.trim(),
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
                            Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Compartir link de inscripción")
                    }
                }
            }
        }

        SeccionFormulario("Datos personales", Icons.Rounded.Person) {
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre completo") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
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
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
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
                leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null) },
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
                leadingIcon = { Icon(Icons.Rounded.Work, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = cedula,
                onValueChange = { cedula = it },
                label = { Text("Cédula de ciudadanía") },
                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = fechaExpedicion,
                onValueChange = { fechaExpedicion = it },
                label = { Text("Fecha de expedición") },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                singleLine = true,
                placeholder = { Text("AAAA-MM-DD") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        SeccionFormulario("Proceso del alumno", Icons.Rounded.School) {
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

        SeccionFormulario("Paquete y clases", Icons.Rounded.Payments) {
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

        SeccionFormulario("Notas", Icons.Rounded.StickyNote2) {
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
internal fun SelectorCategoria(
    titulo: String,
    seleccionada: String,
    opciones: List<String>,
    tipo: TipoVehiculo,
    onCambio: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    val icono = if (tipo == TipoVehiculo.MOTO) Icons.Rounded.TwoWheeler
    else Icons.Rounded.DirectionsCar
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
