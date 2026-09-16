package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Navigation
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.platform.LocalContext
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.AccionesContacto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoChoque
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale

class CalendarioViewModel(
    private val sesionRepo: SesionRepository,
    alumnoRepo: AlumnoRepository,
    vehiculoRepo: VehiculoRepository
) : ViewModel() {

    val sesiones: Flow<List<SesionConDetalle>> = sesionRepo.observarSesiones()
    /** Todos los alumnos (incluye terminados). Útil para resolver la
     *  selección al editar una sesión existente. */
    val alumnos: Flow<List<AlumnoEntity>> = alumnoRepo.observarAlumnos()
    /** Solo alumnos activos: lo que se ofrece en el dropdown para agendar
     *  clases nuevas. Los terminados no aparecen. */
    val alumnosActivos: Flow<List<AlumnoEntity>> = alumnoRepo.observarActivos()
    val vehiculos: Flow<List<VehiculoEntity>> = vehiculoRepo.observarVehiculos()

    suspend fun validarPicoYPlaca(vehiculoId: Long, fechaMillis: Long, ciudad: String) =
        sesionRepo.validarPicoYPlaca(vehiculoId, fechaMillis, ciudad)

    suspend fun validarChoqueHorario(
        fechaInicioMillis: Long,
        numeroClases: Int,
        excluirId: Long
    ): ResultadoChoque =
        sesionRepo.validarChoqueHorario(fechaInicioMillis, numeroClases, excluirId)

    suspend fun advertenciasDeTopes(
        alumnoId: Long,
        fechaInicioMillis: Long,
        numeroClases: Int,
        excluirId: Long
    ): List<String> =
        sesionRepo.advertenciasDeTopes(
            alumnoId, fechaInicioMillis, numeroClases, excluirId
        )

    fun agendar(sesion: SesionEntity) {
        viewModelScope.launch { sesionRepo.agendar(sesion) }
    }

    fun actualizar(sesion: SesionEntity) {
        viewModelScope.launch { sesionRepo.actualizar(sesion) }
    }

    fun cancelar(sesionId: Long) {
        viewModelScope.launch { sesionRepo.cancelar(sesionId) }
    }

    fun eliminar(sesionId: Long) {
        viewModelScope.launch { sesionRepo.eliminar(sesionId) }
    }

    companion object {
        fun factory(s: SesionRepository, a: AlumnoRepository, v: VehiculoRepository) =
            viewModelFactory { initializer { CalendarioViewModel(s, a, v) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarioScreen(
    sesionRepo: SesionRepository,
    alumnoRepo: AlumnoRepository,
    vehiculoRepo: VehiculoRepository,
    onTomarEvidencia: (Long) -> Unit,
    prefsContacto: PreferenciasContacto
) {
    val vm: CalendarioViewModel =
        viewModel(factory = CalendarioViewModel.factory(sesionRepo, alumnoRepo, vehiculoRepo))
    val contacto = rememberContactoLauncher(prefsContacto)
    val sesiones by vm.sesiones.collectAsState(initial = emptyList())

    var mesActual by remember { mutableStateOf(YearMonth.now()) }
    var diaSel by remember { mutableStateOf(LocalDate.now()) }
    var mostrarFormulario by remember { mutableStateOf(false) }
    var sesionAEditar by remember { mutableStateOf<SesionEntity?>(null) }
    var sesionAConfirmarCancelar by remember { mutableStateOf<SesionEntity?>(null) }
    var sesionAConfirmarEliminar by remember { mutableStateOf<SesionEntity?>(null) }

    val zona = ZoneId.systemDefault()
    val diasConClases = remember(sesiones) {
        sesiones.asSequence()
            .filter { it.sesion.estado != EstadoSesion.CANCELADA }
            .map { Instant.ofEpochMilli(it.sesion.fechaInicio).atZone(zona).toLocalDate() }
            .toSet()
    }
    val sesionesDelDia = remember(sesiones, diaSel) {
        sesiones.filter {
            Instant.ofEpochMilli(it.sesion.fechaInicio).atZone(zona).toLocalDate() == diaSel
        }
    }
    val nombreFestivo = FestivosColombia.nombre(diaSel)

    Scaffold(
        topBar = { TopAppBar(title = { Text("Calendario de clases") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarFormulario = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Agendar clase")
            }
        }
    ) { padding ->
        // Un solo LazyColumn para que el calendario, la cabecera y la lista
        // de clases scrolleen como una sola pieza. Antes el calendario quedaba
        // fijo y solo la lista se movía, lo que se sentía "rígido".
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 12.dp, vertical = 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    MesCalendario(
                        mesActual = mesActual,
                        diaSeleccionado = diaSel,
                        diasConClases = diasConClases,
                        onMesAnterior = { mesActual = mesActual.minusMonths(1) },
                        onMesSiguiente = { mesActual = mesActual.plusMonths(1) },
                        onSeleccionDia = {
                            diaSel = it
                            mesActual = YearMonth.from(it)
                        }
                    )
                }
            }
            item {
                CabeceraDiaSeleccionado(diaSel, nombreFestivo, sesionesDelDia.size)
            }
            if (sesionesDelDia.isEmpty()) {
                item {
                    EmptyState(
                        icono = Icons.Filled.Event,
                        titulo = "Día libre",
                        descripcion = "No tienes clases este día. Toca + para agendar una.",
                        accion = EmptyStateAccion(
                            texto = "Agendar clase",
                            icono = Icons.Filled.Add,
                            onClick = { mostrarFormulario = true }
                        )
                    )
                }
            } else {
                items(sesionesDelDia, key = { it.sesion.id }) { detalle ->
                    SesionCard(
                        detalle = detalle,
                        contacto = contacto,
                        onTomarEvidencia = { onTomarEvidencia(detalle.sesion.id) },
                        onEditar = { sesionAEditar = detalle.sesion },
                        onCancelar = { sesionAConfirmarCancelar = detalle.sesion },
                        onEliminar = { sesionAConfirmarEliminar = detalle.sesion }
                    )
                }
            }
            // Espacio inferior para que el FAB no tape la última tarjeta.
            item {
                androidx.compose.foundation.layout.Spacer(
                    modifier = Modifier.padding(bottom = 72.dp)
                )
            }
        }
    }

    ContactoDialogs(contacto)

    if (mostrarFormulario) {
        // La clase nueva arranca en el DÍA seleccionado en el calendario (no
        // en "hoy") con la hora actual como punto de partida, que el
        // instructor ajusta en el selector.
        val fechaSugerida = remember(diaSel) {
            diaSel.atTime(java.time.LocalTime.now().withSecond(0).withNano(0))
                .atZone(zona).toInstant().toEpochMilli()
        }
        AgendarOEditarDialog(
            vm = vm,
            sesionInicial = null,
            onConfirmar = { vm.agendar(it); mostrarFormulario = false },
            onCancelar = { mostrarFormulario = false },
            fechaSugerida = fechaSugerida
        )
    }

    sesionAEditar?.let { sesion ->
        AgendarOEditarDialog(
            vm = vm,
            sesionInicial = sesion,
            onConfirmar = { vm.actualizar(it); sesionAEditar = null },
            onCancelar = { sesionAEditar = null }
        )
    }

    sesionAConfirmarCancelar?.let { sesion ->
        AlertDialog(
            onDismissRequest = { sesionAConfirmarCancelar = null },
            title = { Text("Cancelar clase") },
            text = {
                Text("¿Seguro que quieres cancelar esta clase? Podrás eliminarla luego del listado.")
            },
            confirmButton = {
                Button(onClick = {
                    vm.cancelar(sesion.id)
                    sesionAConfirmarCancelar = null
                }) { Text("Sí, cancelar") }
            },
            dismissButton = {
                TextButton(onClick = { sesionAConfirmarCancelar = null }) { Text("Volver") }
            }
        )
    }

    sesionAConfirmarEliminar?.let { sesion ->
        AlertDialog(
            onDismissRequest = { sesionAConfirmarEliminar = null },
            title = { Text("Eliminar clase") },
            text = { Text("Esta clase se borrará por completo. ¿Continuar?") },
            confirmButton = {
                Button(onClick = {
                    vm.eliminar(sesion.id)
                    sesionAConfirmarEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { sesionAConfirmarEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun CabeceraDiaSeleccionado(
    dia: LocalDate,
    nombreFestivo: String?,
    cantidadClases: Int
) {
    val fmt = remember { SimpleDateFormat("EEEE dd 'de' MMMM", Locale("es", "CO")) }
    val fecha = Date.from(dia.atStartOfDay(ZoneId.systemDefault()).toInstant())
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            fmt.format(fecha).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (nombreFestivo != null) {
            Text("Festivo: $nombreFestivo", color = MaterialTheme.colorScheme.error)
        }
        Text(
            if (cantidadClases == 0) "Sin clases" else "$cantidadClases clase(s)",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private val formatoHora = SimpleDateFormat("hh:mm a", Locale("es", "CO"))
private val formatoDiaLargo = SimpleDateFormat("EEEE dd 'de' MMMM", Locale("es", "CO"))

/** Mensaje pre-redactado para recordarle la clase al alumno por WhatsApp. */
private fun mensajeRecordatorio(nombre: String, s: SesionEntity): String {
    val dia = formatoDiaLargo.format(Date(s.fechaInicio))
    val hora = formatoHora.format(Date(s.fechaInicio))
    val emoji = if (s.tipoClase ==
        com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo.MOTO) "🏍" else "🚗"
    val primerNombre = nombre.trim().substringBefore(' ')
    return "Hola $primerNombre 👋 Te recuerdo tu clase de conducción $emoji " +
        "el $dia a las $hora (${s.duracionMinutos} min). " +
        "Por favor está listo(a) unos minutos antes. ¡Nos vemos!"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SesionCard(
    detalle: SesionConDetalle,
    contacto: ContactoLauncher,
    onTomarEvidencia: () -> Unit,
    onEditar: () -> Unit,
    onCancelar: () -> Unit,
    onEliminar: () -> Unit
) {
    val s = detalle.sesion
    val context = LocalContext.current
    // La evidencia se puede tomar hoy o antes: en el futuro no tiene sentido
    // (aún no ha ocurrido la clase). Comparamos fechas locales, no millis, para
    // que "hoy más tarde" siga siendo válido.
    val puedeTomarEvidencia = Instant.ofEpochMilli(s.fechaInicio)
        .atZone(ZoneId.systemDefault()).toLocalDate() <= LocalDate.now()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(detalle.alumno.nombre, fontWeight = FontWeight.Bold)
            Text("Hora: ${formatoHora.format(Date(s.fechaInicio))}")
            val emoji = if (s.tipoClase ==
                com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo.MOTO) "🏍" else "🚗"
            Text("$emoji ${s.tipoClase} · ${s.numeroClases} clase(s) · ${s.duracionMinutos} min · ${s.ciudad}")
            detalle.vehiculo?.let { Text("Vehículo: ${it.placa} (${it.tipo})") }
            Text(
                "Estado: ${s.estado}",
                color = when (s.estado) {
                    EstadoSesion.TOMADA -> Color(0xFF2E7D32)
                    EstadoSesion.CANCELADA -> Color(0xFFC62828)
                    EstadoSesion.PROGRAMADA -> MaterialTheme.colorScheme.primary
                }
            )
            // Atajos de contacto: llamar, WhatsApp y abrir en Waze hacia la
            // dirección del alumno. Mismos atajos que la tarjeta de Alumnos.
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledIconButton(
                    onClick = { AccionesContacto.llamar(context, detalle.alumno.telefono) }
                ) { Icon(Icons.Filled.Call, contentDescription = "Llamar") }
                FilledIconButton(
                    onClick = { contacto.whatsApp(detalle.alumno.telefono) }
                ) { Icon(Icons.Filled.Message, contentDescription = "WhatsApp") }
                FilledIconButton(
                    onClick = { contacto.mapas(detalle.alumno.direccion) }
                ) { Icon(Icons.Filled.Navigation, contentDescription = "Abrir en mapa") }
                if (s.estado == EstadoSesion.PROGRAMADA) {
                    // Abre WhatsApp con el recordatorio ya redactado; el
                    // instructor solo revisa y envía. Reduce inasistencias.
                    OutlinedButton(onClick = {
                        contacto.whatsApp(
                            detalle.alumno.telefono,
                            mensajeRecordatorio(detalle.alumno.nombre, s)
                        )
                    }) { Text("Recordar clase") }
                }
            }
            // FlowRow: si los 3 botones no caben en una sola línea (pantalla
            // angosta), se bajan automáticamente. Antes "Cancelar" se cortaba.
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (s.estado) {
                    EstadoSesion.PROGRAMADA -> {
                        Button(
                            onClick = onTomarEvidencia,
                            enabled = puedeTomarEvidencia
                        ) { Text("Tomar evidencia") }
                        OutlinedButton(onClick = onEditar) { Text("Editar") }
                        TextButton(onClick = onCancelar) { Text("Cancelar") }
                    }
                    EstadoSesion.CANCELADA -> {
                        OutlinedButton(onClick = onEditar) { Text("Reprogramar") }
                        TextButton(onClick = onEliminar) { Text("Eliminar") }
                    }
                    EstadoSesion.TOMADA -> {
                        // Sesión cerrada: solo lectura.
                    }
                }
            }
            if (s.estado == EstadoSesion.PROGRAMADA && !puedeTomarEvidencia) {
                Text(
                    "La evidencia se puede tomar el día de la clase o después.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
