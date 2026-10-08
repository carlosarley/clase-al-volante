package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.repository.ResultadoChoque
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import com.carlostamayo.clasealvolante.ui.common.AvisoFormulario
import com.carlostamayo.clasealvolante.ui.common.DialogoFormulario
import com.carlostamayo.clasealvolante.ui.common.SeccionFormulario
import com.carlostamayo.clasealvolante.ui.common.TonoAviso
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
    // Una clase que se edita conserva la duración con la que se agendó; una
    // nueva toma la que está en la configuración.
    val minutosPorClase = remember(sesionInicial) {
        sesionInicial?.minutosPorClase ?: vm.minutosPorClase()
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
    // Topes del alumno (máx. clases al día y máx. días con reserva), clases
    // sueltas en el paquete y horas fuera del horario. Aquí solo advierten:
    // agendando a mano el instructor puede saltárselos.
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
        val res = vm.validarChoqueHorario(
            fechaMillis, numeroClases, sesionInicial?.id ?: 0L, minutosPorClase
        )
        avisoChoque = when (res) {
            ResultadoChoque.SinChoque -> null
            is ResultadoChoque.HayChoque -> "Ya hay otra clase programada en ese horario."
        }
    }

    // Congelar un día es "no me lo ofrezcas más en la web"; agendar a mano ahí
    // sigue siendo decisión del instructor, así que solo se advierte.
    val diasBloqueados by vm.diasBloqueados.collectAsState()
    // Puntos en el selector de día, para ver dónde ya hay clases.
    val sesiones by vm.sesiones.collectAsState(initial = emptyList())
    val diasConClases = remember(sesiones) {
        sesiones.asSequence()
            .filter { it.sesion.estado != EstadoSesion.CANCELADA }
            .map {
                Instant.ofEpochMilli(it.sesion.fechaInicio)
                    .atZone(ZoneId.systemDefault()).toLocalDate()
            }
            .toSet()
    }
    val diaCongelado = remember(diasBloqueados, fechaMillis) {
        Instant.ofEpochMilli(fechaMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate() in diasBloqueados
    }
    // Igual con las horas congeladas: se avisa, no se impide.
    val rangosCongelados by vm.rangosCongelados.collectAsState()
    val pisaHoraCongelada = remember(rangosCongelados, fechaMillis, numeroClases) {
        val inicio = Instant.ofEpochMilli(fechaMillis).atZone(ZoneId.systemDefault())
        val fin = inicio.plusMinutes((numeroClases * minutosPorClase).toLong())
        rangosCongelados[inicio.toLocalDate()].orEmpty().any { r ->
            val desde = inicio.toLocalDate().atTime(r.inicio).atZone(inicio.zone)
            val hasta = inicio.toLocalDate().atTime(r.fin).atZone(inicio.zone)
            inicio < hasta && fin > desde
        }
    }

    // Y los topes del alumno, que dependen de a quién se le agenda.
    LaunchedEffect(alumnoSel, fechaMillis, numeroClases, tipoClase) {
        val a = alumnoSel
        avisosTopes = if (a == null) emptyList()
        else vm.advertenciasDeTopes(
            a.id, fechaMillis, numeroClases, sesionInicial?.id ?: 0L, tipoClase,
            minutosPorClase
        )
    }

    DialogoFormulario(
        titulo = when {
            sesionInicial == null -> "Agendar clase"
            sesionInicial.estado == EstadoSesion.CANCELADA -> "Reprogramar clase"
            else -> "Editar clase"
        },
        subtitulo = alumnoSel?.nombre ?: "Escoge el alumno, el día y la hora",
        icono = Icons.Rounded.EventAvailable,
        onCerrar = onCancelar,
        acciones = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
            Button(
                onClick = {
                    val a = alumnoSel ?: return@Button
                    val base = sesionInicial ?: SesionEntity(
                        alumnoId = a.id,
                        vehiculoId = vehiculoSel?.id,
                        fechaInicio = fechaMillis,
                        numeroClases = numeroClases,
                        minutosPorClase = minutosPorClase,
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
        }
    ) {
        SeccionFormulario("Alumno", Icons.Rounded.Person) {
            // Si estamos editando una sesión cuyo alumno ya está terminado, lo
            // dejamos visible en el dropdown para que el instructor sepa a
            // quién pertenece la clase y pueda reasignarla si quiere.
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
        }

        SeccionFormulario("Cuándo", Icons.Rounded.Schedule) {
            SelectorFechaHora(
                fechaMillis = fechaMillis,
                onCambio = { fechaMillis = it },
                diasBloqueados = diasBloqueados,
                diasConClases = diasConClases
            )
            ContadorFila(
                etiqueta = "Clases seguidas",
                valor = "$numeroClases clases de $minutosPorClase min · " +
                    LimitesReserva.duracionTexto(numeroClases, minutosPorClase),
                onMenos = { if (numeroClases > 1) numeroClases-- },
                onMas = { numeroClases++ },
                habilitarMenos = numeroClases > 1
            )
            if (sesionInicial == null) {
                ContadorFila(
                    etiqueta = "Repetir cada semana",
                    valor = if (semanas == 1) "solo esta clase"
                    else "$semanas semanas seguidas",
                    onMenos = { if (semanas > 1) semanas-- },
                    onMas = { if (semanas < 20) semanas++ },
                    habilitarMenos = semanas > 1,
                    habilitarMas = semanas < 20
                )
                if (semanas > 1) {
                    Text(
                        "Se crearán $semanas clases, una cada semana el mismo " +
                            "día y hora. Revisa el calendario por si alguna choca.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        SeccionFormulario("Vehículo", Icons.Rounded.DirectionsCar) {
            SelectorDropdown(
                label = "Vehículo",
                opciones = vehiculos,
                seleccion = vehiculoSel,
                textoDe = { "${it.placa} (${it.tipo})" },
                onSeleccion = { vehiculoSel = it }
            )
            if (vehiculos.isEmpty()) {
                Text(
                    "Aún no tienes vehículos. Agrégalos en Cuenta → Mis vehículos para " +
                        "que la app te avise si la clase cae en Pico y Placa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                "Tipo de clase",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        }

        // Los avisos van juntos al final, cada uno en su recuadro: el rojo
        // impide guardar, los demás solo informan.
        avisoChoque?.let { AvisoFormulario(it, TonoAviso.BLOQUEO) }
        avisoPicoYPlaca?.let { AvisoFormulario(it, TonoAviso.ADVERTENCIA) }
        avisosTopes.forEach { AvisoFormulario(it, TonoAviso.ADVERTENCIA) }
        if (diaCongelado) {
            AvisoFormulario(
                "Ese día lo tienes congelado. Puedes agendar esta clase a mano; " +
                    "el resto del día sigue congelado en la web.",
                TonoAviso.INFO,
                simbolo = "❄"
            )
        } else if (pisaHoraCongelada) {
            AvisoFormulario(
                "La clase cae en una hora que congelaste: no se ofrece en la " +
                    "web, pero puedes agendar a mano.",
                TonoAviso.INFO,
                simbolo = "❄"
            )
        }
    }
}

/**
 * Fila de "menos / más" para cantidades chicas (clases seguidas, repetición
 * semanal). Antes eran dos TextButton con "-" y "+" pegados al texto, que no
 * se leían como botones.
 */
@Composable
private fun ContadorFila(
    etiqueta: String,
    valor: String,
    onMenos: () -> Unit,
    onMas: () -> Unit,
    habilitarMenos: Boolean = true,
    habilitarMas: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                etiqueta,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                valor,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledIconButton(onClick = onMenos, enabled = habilitarMenos) {
            Icon(Icons.Rounded.Remove, contentDescription = "Quitar uno")
        }
        FilledIconButton(onClick = onMas, enabled = habilitarMas) {
            Icon(Icons.Rounded.Add, contentDescription = "Agregar uno")
        }
    }
}

/**
 * Escoge el día de la clase con el mismo calendario de la pestaña: trae la
 * fila Lun–Dom (el DatePicker de Material no la mostraba) y deja ver los días
 * congelados. Se pueden escoger igual: agendar a mano una clase urgente ahí
 * no descongela el resto del día.
 */
@Composable
internal fun SelectorDiaDialog(
    inicial: LocalDate,
    diasBloqueados: Set<LocalDate>,
    diasConClases: Set<LocalDate>,
    onElegir: (LocalDate) -> Unit,
    onCancelar: () -> Unit
) {
    var elegido by remember(inicial) { mutableStateOf(inicial) }
    var mesVisto by remember(inicial) { mutableStateOf(YearMonth.from(inicial)) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Día de la clase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MesCalendario(
                    mesActual = mesVisto,
                    diaSeleccionado = elegido,
                    diasConClases = diasConClases,
                    diasBloqueados = diasBloqueados,
                    onMesAnterior = { mesVisto = mesVisto.minusMonths(1) },
                    onMesSiguiente = { mesVisto = mesVisto.plusMonths(1) },
                    onSeleccionDia = {
                        elegido = it
                        mesVisto = YearMonth.from(it)
                    }
                )
                if (diasBloqueados.isNotEmpty()) {
                    Text(
                        "❄ Los días tachados están congelados. Igual puedes " +
                            "escogerlos para una clase urgente: el resto del " +
                            "día sigue congelado en la web.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onElegir(elegido) }) { Text("Siguiente") }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorFechaHora(
    fechaMillis: Long,
    onCambio: (Long) -> Unit,
    diasBloqueados: Set<LocalDate>,
    diasConClases: Set<LocalDate>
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
        SelectorDiaDialog(
            inicial = remember(fechaMillis) {
                Instant.ofEpochMilli(fechaMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            },
            diasBloqueados = diasBloqueados,
            diasConClases = diasConClases,
            onElegir = { elegido ->
                anio = elegido.year
                mes = elegido.monthValue - 1
                dia = elegido.dayOfMonth
                mostrarFecha = false
                mostrarHora = true
            },
            onCancelar = { mostrarFecha = false }
        )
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

