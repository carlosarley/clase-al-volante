package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.repository.ResultadoChoque
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val formatoFecha = SimpleDateFormat("EEE dd MMM yyyy, hh:mm a", Locale("es", "CO"))

/**
 * Diálogo reutilizable para AGENDAR o EDITAR una clase. Si `sesionInicial`
 * es null se comporta como "nueva"; si llega con valor, precarga los campos.
 *
 * `fechaSugerida` (solo para nuevas): fecha con la que arranca el selector —
 * el día seleccionado en el calendario, no "hoy". Así, si el instructor está
 * parado en el sábado 11 y toca +, el diálogo ya propone el sábado 11.
 *
 * El callback `onConfirmar` recibe la sesión final con los datos editados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendarOEditarDialog(
    vm: CalendarioViewModel,
    sesionInicial: SesionEntity?,
    onConfirmar: (SesionEntity) -> Unit,
    onCancelar: () -> Unit,
    fechaSugerida: Long? = null
) {
    // `alumnos` (todos) se usa solo para resolver la selección cuando se
    // edita una sesión cuyo alumno ya fue marcado como terminado. El
    // dropdown ofrece únicamente `alumnosActivos` para no permitir agendar
    // clases nuevas a quien ya terminó su paquete.
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())
    val alumnosActivos by vm.alumnosActivos.collectAsState(initial = emptyList())
    val vehiculos by vm.vehiculos.collectAsState(initial = emptyList())

    var alumnoSel by remember(sesionInicial) {
        mutableStateOf(alumnos.firstOrNull { it.id == sesionInicial?.alumnoId })
    }
    var vehiculoSel by remember(sesionInicial) {
        mutableStateOf(vehiculos.firstOrNull { it.id == sesionInicial?.vehiculoId })
    }
    var numeroClases by remember(sesionInicial) {
        mutableStateOf(sesionInicial?.numeroClases ?: 1)
    }
    var tipoClase by remember(sesionInicial) {
        mutableStateOf(sesionInicial?.tipoClase ?: TipoVehiculo.CARRO)
    }
    val ciudad = sesionInicial?.ciudad ?: "Bogotá"
    var fechaMillis by remember(sesionInicial) {
        mutableStateOf(
            sesionInicial?.fechaInicio ?: fechaSugerida ?: System.currentTimeMillis()
        )
    }
    var avisoPicoYPlaca by remember { mutableStateOf<String?>(null) }
    var avisoChoque by remember { mutableStateOf<String?>(null) }
    // Topes del alumno (máx. clases al día y máx. días con reserva). Aquí solo
    // advierten: agendando a mano el instructor puede saltárselos.
    var avisosTopes by remember { mutableStateOf<List<String>>(emptyList()) }

    // Repetición semanal (solo para clases nuevas): 1 = solo esta clase.
    // Con N > 1 se crean N sesiones, una por semana, mismo día y hora.
    var semanas by remember(sesionInicial) { mutableStateOf(1) }

    // Al elegir un vehículo, autocompleta el tipo de clase con el tipo del vehículo.
    LaunchedEffect(vehiculoSel) {
        vehiculoSel?.let { tipoClase = it.tipo }
    }

    // Si la lista de alumnos llega después del initial, reintenta la asociación.
    LaunchedEffect(alumnos, sesionInicial) {
        if (alumnoSel == null && sesionInicial != null) {
            alumnoSel = alumnos.firstOrNull { it.id == sesionInicial.alumnoId }
        }
    }
    LaunchedEffect(vehiculos, sesionInicial) {
        if (vehiculoSel == null && sesionInicial != null) {
            vehiculoSel = vehiculos.firstOrNull { it.id == sesionInicial.vehiculoId }
        }
    }

    // Recalcula Pico y Placa cuando cambia el vehículo o la fecha.
    LaunchedEffect(vehiculoSel, fechaMillis) {
        val v = vehiculoSel
        avisoPicoYPlaca = if (v != null) {
            when (val r = vm.validarPicoYPlaca(v.id, fechaMillis, ciudad)) {
                is ResultadoPicoYPlaca.ConRestriccion -> r.motivo
                ResultadoPicoYPlaca.SinRestriccion -> null
            }
        } else null
    }

    // Recalcula choque de horarios al cambiar fecha o # clases.
    LaunchedEffect(fechaMillis, numeroClases) {
        val res = vm.validarChoqueHorario(fechaMillis, numeroClases, sesionInicial?.id ?: 0L)
        avisoChoque = when (res) {
            ResultadoChoque.SinChoque -> null
            is ResultadoChoque.HayChoque -> "Ya hay otra clase programada en ese horario."
        }
    }

    // Y los topes del alumno, que dependen de a quién se le agenda.
    LaunchedEffect(alumnoSel, fechaMillis, numeroClases) {
        val a = alumnoSel
        avisosTopes = if (a == null) emptyList()
        else vm.advertenciasDeTopes(
            a.id, fechaMillis, numeroClases, sesionInicial?.id ?: 0L
        )
    }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (sesionInicial == null) "Agendar clase" else "Editar clase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Si estamos editando una sesión cuyo alumno ya está
                // terminado, lo dejamos visible en el dropdown para que el
                // instructor sepa a quién pertenece la clase y pueda
                // reasignarla si quiere.
                val seleccionado = alumnoSel
                val opcionesAlumno = if (
                    seleccionado != null &&
                    alumnosActivos.none { it.id == seleccionado.id }
                ) listOf(seleccionado) + alumnosActivos else alumnosActivos
                SelectorDropdown(
                    label = "Alumno",
                    opciones = opcionesAlumno,
                    seleccion = alumnoSel,
                    textoDe = { it.nombre },
                    onSeleccion = { alumnoSel = it }
                )
                SelectorDropdown(
                    label = "Vehículo",
                    opciones = vehiculos,
                    seleccion = vehiculoSel,
                    textoDe = { "${it.placa} (${it.tipo})" },
                    onSeleccion = { vehiculoSel = it }
                )
                Text("Tipo de clase", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tipoClase == TipoVehiculo.CARRO,
                        onClick = { tipoClase = TipoVehiculo.CARRO },
                        label = { Text("🚗 Carro") }
                    )
                    FilterChip(
                        selected = tipoClase == TipoVehiculo.MOTO,
                        onClick = { tipoClase = TipoVehiculo.MOTO },
                        label = { Text("🏍 Moto") }
                    )
                }
                SelectorFechaHora(
                    fechaMillis = fechaMillis,
                    onCambio = { fechaMillis = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Clases: ")
                    TextButton(onClick = { if (numeroClases > 1) numeroClases-- }) { Text("-") }
                    Text("$numeroClases (${numeroClases * 45} min)")
                    TextButton(onClick = { numeroClases++ }) { Text("+") }
                }
                if (sesionInicial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Repetir: ")
                        TextButton(onClick = { if (semanas > 1) semanas-- }) { Text("-") }
                        Text(
                            if (semanas == 1) "solo esta clase"
                            else "$semanas semanas seguidas"
                        )
                        TextButton(onClick = { if (semanas < 20) semanas++ }) { Text("+") }
                    }
                    if (semanas > 1) {
                        Text(
                            "Se crearán $semanas clases, una cada semana el mismo " +
                                "día y hora. Revisa el calendario por si alguna choca.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                avisoPicoYPlaca?.let {
                    Text("⚠ $it", color = MaterialTheme.colorScheme.error)
                }
                avisoChoque?.let {
                    Text("⛔ $it", color = MaterialTheme.colorScheme.error)
                }
                avisosTopes.forEach {
                    Text(
                        "⚠ $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val a = alumnoSel ?: return@Button
                    val base = sesionInicial ?: SesionEntity(
                        alumnoId = a.id,
                        vehiculoId = vehiculoSel?.id,
                        fechaInicio = fechaMillis,
                        numeroClases = numeroClases,
                        ciudad = ciudad,
                        tipoClase = tipoClase
                    )
                    val sesionFinal = base.copy(
                        alumnoId = a.id,
                        vehiculoId = vehiculoSel?.id,
                        fechaInicio = fechaMillis,
                        numeroClases = numeroClases,
                        ciudad = ciudad,
                        tipoClase = tipoClase
                    )
                    if (sesionInicial == null && semanas > 1) {
                        // Repetición semanal: una sesión nueva por semana.
                        // id=0 en cada copia para que Room genere ids propios.
                        val unaSemanaMs = 7L * 24 * 60 * 60 * 1000
                        (0 until semanas).forEach { i ->
                            onConfirmar(
                                sesionFinal.copy(
                                    id = 0,
                                    fechaInicio = fechaMillis + i * unaSemanaMs
                                )
                            )
                        }
                    } else {
                        onConfirmar(sesionFinal)
                    }
                },
                enabled = alumnoSel != null && avisoChoque == null
            ) {
                Text(
                    when {
                        sesionInicial != null -> "Guardar"
                        semanas > 1 -> "Agendar $semanas clases"
                        else -> "Agendar"
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorFechaHora(
    fechaMillis: Long,
    onCambio: (Long) -> Unit
) {
    var mostrarFecha by remember { mutableStateOf(false) }
    var mostrarHora by remember { mutableStateOf(false) }
    var anio by remember { mutableStateOf(0) }
    var mes by remember { mutableStateOf(0) }
    var dia by remember { mutableStateOf(0) }

    OutlinedButton(onClick = { mostrarFecha = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Fecha y hora: ${formatoFecha.format(Date(fechaMillis))}")
    }

    if (mostrarFecha) {
        // El DatePicker interpreta los millis en UTC: si le pasamos el
        // instante local directo, de noche (Colombia = UTC-5 después de las
        // 7 PM) abriría marcando el día SIGUIENTE. Convertimos la fecha local
        // a medianoche UTC para que siempre resalte el día correcto.
        val inicialUtc = remember(fechaMillis) {
            java.time.Instant.ofEpochMilli(fechaMillis)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                .atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val estadoFecha = rememberDatePickerState(initialSelectedDateMillis = inicialUtc)
        DatePickerDialog(
            onDismissRequest = { mostrarFecha = false },
            confirmButton = {
                TextButton(onClick = {
                    estadoFecha.selectedDateMillis?.let { millisUtc ->
                        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                            .apply { timeInMillis = millisUtc }
                        anio = utc.get(Calendar.YEAR)
                        mes = utc.get(Calendar.MONTH)
                        dia = utc.get(Calendar.DAY_OF_MONTH)
                    }
                    mostrarFecha = false
                    mostrarHora = true
                }) { Text("Siguiente") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarFecha = false }) { Text("Cancelar") }
            }
        ) { DatePicker(state = estadoFecha) }
    }

    if (mostrarHora) {
        val base = Calendar.getInstance().apply { timeInMillis = fechaMillis }
        val estadoHora = rememberTimePickerState(
            initialHour = base.get(Calendar.HOUR_OF_DAY),
            initialMinute = base.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { mostrarHora = false },
            title = { Text("Hora de inicio") },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                TextButton(onClick = {
                    val local = Calendar.getInstance().apply {
                        set(anio, mes, dia, estadoHora.hour, estadoHora.minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onCambio(local.timeInMillis)
                    mostrarHora = false
                }) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarHora = false }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SelectorDropdown(
    label: String,
    opciones: List<T>,
    seleccion: T?,
    textoDe: (T) -> String,
    onSeleccion: (T) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expandido, onExpandedChange = { expandido = it }) {
        OutlinedTextField(
            value = seleccion?.let(textoDe) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandido) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false }
        ) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(textoDe(opcion)) },
                    onClick = {
                        onSeleccion(opcion)
                        expandido = false
                    }
                )
            }
        }
    }
}

