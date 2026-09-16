package com.carlostamayo.clasealvolante.ui.reservas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.CancelacionPendiente
import com.carlostamayo.clasealvolante.data.repository.CancelacionRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoCancelacion
import com.carlostamayo.clasealvolante.data.repository.ReservaPendiente
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.carlostamayo.clasealvolante.data.repository.ReservaRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoAprobacion
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.util.LinkAgenda
import kotlinx.coroutines.launch

/**
 * Reserva para la que hay que escoger a qué alumno corresponde. No es privada
 * porque el ViewModel la expone en una propiedad pública.
 */
data class EligiendoAlumno(
    val reserva: ReservaPendiente,
    val candidatos: List<AlumnoEntity>
)

/** Petición de cancelación con los datos ya resueltos para mostrarla. */
data class CancelacionConDetalle(
    val peticion: CancelacionPendiente,
    val alumnoNombre: String,
    val cuando: String
)

class ReservasViewModel(
    private val repo: ReservaRepository,
    private val cancelaciones: CancelacionRepository,
    private val accesos: AccesoAgendaRepository,
    private val alumnos: AlumnoRepository
) : ViewModel() {

    val reservas = repo.observar()

    /**
     * Peticiones de cancelación con el nombre del alumno y la fecha de la
     * clase ya resueltos: el documento de Firestore solo trae referencias.
     */
    val cancelacionesPendientes: Flow<List<CancelacionConDetalle>> =
        cancelaciones.observar().map { lista ->
            lista.map { peticion ->
                val sesion = cancelaciones.sesionDe(peticion)
                CancelacionConDetalle(
                    peticion = peticion,
                    alumnoNombre = cancelaciones.alumnoDe(peticion)?.nombre ?: "Un alumno",
                    cuando = sesion?.let { textoDeSesion(it) }
                        ?: "Esa clase ya no está en tu agenda"
                )
            }
        }

    private fun textoDeSesion(sesion: SesionEntity): String {
        val inicio = java.time.Instant.ofEpochMilli(sesion.fechaInicio)
            .atZone(java.time.ZoneId.systemDefault())
        return FMT_CANCELACION.format(inicio).replaceFirstChar { it.uppercase() } +
            " · ${sesion.numeroClases} clases"
    }

    fun aceptarCancelacion(peticion: CancelacionPendiente) {
        viewModelScope.launch {
            aviso = when (cancelaciones.aceptar(peticion)) {
                is ResultadoCancelacion.Cancelada ->
                    "Clase cancelada. El cupo quedó libre."
                ResultadoCancelacion.ClaseNoEncontrada ->
                    "Esa clase ya no existía en tu agenda."
            }
        }
    }

    fun rechazarCancelacion(peticion: CancelacionPendiente) {
        viewModelScope.launch {
            cancelaciones.rechazar(peticion)
            aviso = "Petición descartada. La clase sigue en pie."
        }
    }

    /** Alumnos activos entre los que se escoge a quién mandarle el link. */
    val alumnosActivos = alumnos.observarActivos()

    /** Mensaje para el snackbar (resultado de aprobar/rechazar). */
    var aviso by mutableStateOf<String?>(null)
        private set

    /** No null mientras se le pregunta al instructor de quién es la reserva. */
    var eligiendo by mutableStateOf<EligiendoAlumno?>(null)
        private set

    fun aprobar(reserva: ReservaPendiente, alumnoId: Long? = null) {
        viewModelScope.launch {
            when (val r = repo.aprobar(reserva, alumnoId)) {
                is ResultadoAprobacion.Aprobada -> {
                    eligiendo = null
                    aviso = "Clase agendada para ${r.alumno.nombre}."
                }
                is ResultadoAprobacion.RequiereElegirAlumno -> {
                    eligiendo = if (r.candidatos.isEmpty()) {
                        aviso = "Ese teléfono no está registrado. Inscribe " +
                            "primero al alumno y vuelve a aprobar."
                        null
                    } else {
                        EligiendoAlumno(reserva, r.candidatos)
                    }
                }
                ResultadoAprobacion.HorarioOcupado -> {
                    eligiendo = null
                    aviso = "Ya tienes otra clase a esa hora. Rechaza la " +
                        "reserva y coordina otro horario."
                }
                ResultadoAprobacion.SinVehiculoDisponible -> {
                    eligiendo = null
                    aviso = "Ese día no tienes vehículo libre de Pico y Placa " +
                        "para esa clase."
                }
                is ResultadoAprobacion.LimiteClasesPorDia -> {
                    eligiendo = null
                    aviso = "Ese día el alumno ya tiene ${r.yaTiene} clases y " +
                        "pide ${r.pide} más. El máximo es " +
                        "${LimitesReserva.MAX_CLASES_POR_DIA} por día."
                }
                is ResultadoAprobacion.LimiteDias -> {
                    eligiendo = null
                    aviso = "El alumno ya tiene clases apartadas en " +
                        "${r.diasOcupados.size} días (máximo " +
                        "${LimitesReserva.MAX_DIAS_CON_RESERVA}). Debe tomar " +
                        "esas antes de apartar otro día."
                }
                is ResultadoAprobacion.Error -> {
                    eligiendo = null
                    aviso = r.mensaje
                }
            }
        }
    }

    fun rechazar(reserva: ReservaPendiente) {
        viewModelScope.launch {
            repo.rechazar(reserva)
            aviso = "Reserva rechazada."
        }
    }

    fun cerrarSelector() { eligiendo = null }

    fun avisoMostrado() { aviso = null }

    /**
     * Arma el link personal del alumno y abre WhatsApp con el mensaje puesto.
     * Si no se pudo generar (sin sesión o sin red) avisa en vez de mandar un
     * link roto.
     */
    fun enviarLink(context: android.content.Context, alumno: AlumnoEntity) {
        viewModelScope.launch {
            val url = accesos.linkPara(alumno)
            if (url == null) {
                LinkAgenda.avisarFallo(context)
                return@launch
            }
            LinkAgenda.enviarPorWhatsApp(
                context = context,
                url = url,
                telefono = alumno.telefono,
                nombreAlumno = alumno.nombre
            )
        }
    }

    companion object {
        private val FMT_CANCELACION: java.time.format.DateTimeFormatter =
            java.time.format.DateTimeFormatter.ofPattern(
                "EEE d 'de' MMMM, h:mm a", java.util.Locale("es", "CO")
            )

        fun factory(
            repo: ReservaRepository,
            cancelaciones: CancelacionRepository,
            accesos: AccesoAgendaRepository,
            alumnos: AlumnoRepository
        ) = viewModelFactory {
            initializer { ReservasViewModel(repo, cancelaciones, accesos, alumnos) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReservasScreen(
    repo: ReservaRepository,
    cancelaciones: CancelacionRepository,
    accesos: AccesoAgendaRepository,
    alumnos: AlumnoRepository,
    onVolver: () -> Unit
) {
    val vm: ReservasViewModel = viewModel(
        factory = ReservasViewModel.factory(repo, cancelaciones, accesos, alumnos)
    )
    val reservas by vm.reservas.collectAsState(initial = emptyList())
    val peticionesCancelacion by vm.cancelacionesPendientes
        .collectAsState(initial = emptyList())
    val listaAlumnos by vm.alumnosActivos.collectAsState(initial = emptyList())
    val snackbar = remember { SnackbarHostState() }
    var mandandoLink by remember { mutableStateOf(false) }

    LaunchedEffect(vm.aviso) {
        vm.aviso?.let {
            snackbar.showSnackbar(it)
            vm.avisoMostrado()
        }
    }

    vm.eligiendo?.let { estado ->
        SelectorAlumno(
            reserva = estado.reserva,
            candidatos = estado.candidatos,
            onElegir = { vm.aprobar(estado.reserva, it.id) },
            onCancelar = vm::cerrarSelector
        )
    }

    val context = LocalContext.current

    if (mandandoLink) {
        SelectorParaLink(
            alumnos = listaAlumnos,
            onElegir = {
                mandandoLink = false
                vm.enviarLink(context, it)
            },
            onCancelar = { mandandoLink = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Reservas (${reservas.size + peticionesCancelacion.size})")
                },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { mandandoLink = true }) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Compartir link de agenda"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (reservas.isEmpty() && peticionesCancelacion.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "No hay reservas pendientes.\n\n" +
                        "Mándales tu link de agenda a los alumnos: escogen " +
                        "el horario que les sirva y la reserva aparece aquí " +
                        "para que la apruebes.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { mandandoLink = true },
                    modifier = Modifier.padding(top = 20.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text("  Compartir link de agenda")
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Las cancelaciones van primero: son urgentes (liberan un cupo que
            // otro alumno podría tomar) y suelen llegar con el tiempo encima.
            if (peticionesCancelacion.isNotEmpty()) {
                item {
                    Text(
                        "Piden cancelar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                items(peticionesCancelacion, key = { it.peticion.id }) { detalle ->
                    CancelacionCard(
                        detalle = detalle,
                        onAceptar = { vm.aceptarCancelacion(detalle.peticion) },
                        onRechazar = { vm.rechazarCancelacion(detalle.peticion) }
                    )
                }
            }

            if (reservas.isNotEmpty()) {
                item {
                    Text(
                        "Piden clase",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                item {
                    Text(
                        "Al aprobar se agenda la clase y se programa el aviso al " +
                            "alumno. Se revisa de nuevo que la hora siga libre y " +
                            "que tengas vehículo sin Pico y Placa ese día.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(reservas, key = { it.id }) { reserva ->
                    ReservaCard(
                        reserva = reserva,
                        onAprobar = { vm.aprobar(reserva) },
                        onRechazar = { vm.rechazar(reserva) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CancelacionCard(
    detalle: CancelacionConDetalle,
    onAceptar: () -> Unit,
    onRechazar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                detalle.alumnoNombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                detalle.cuando,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (detalle.peticion.motivo.isNotBlank()) {
                Text(
                    "Motivo: ${detalle.peticion.motivo}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                "Si aceptas, la clase queda cancelada y el cupo se libera. " +
                    "Si el aviso llegó tarde según tus términos, descártala y " +
                    "cóbrale la clase.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                OutlinedButton(onClick = onRechazar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                    Text(" Descartar")
                }
                Button(onClick = onAceptar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Text(" Cancelar clase")
                }
            }
        }
    }
}

@Composable
private fun ReservaCard(
    reserva: ReservaPendiente,
    onAprobar: () -> Unit,
    onRechazar: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                reserva.nombre,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                reserva.textoFechaHora(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                buildString {
                    append(if (reserva.tipoClase == TipoVehiculo.MOTO) "🏍 " else "🚗 ")
                    append(reserva.numeroClases)
                    append(if (reserva.numeroClases == 1) " clase de " else " clases de ")
                    append(if (reserva.tipoClase == TipoVehiculo.MOTO) "moto" else "carro")
                    append(" (${reserva.duracionMinutos} min)")
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Tel: ${reserva.telefono}", modifier = Modifier.padding(top = 6.dp))
            if (reserva.notas.isNotBlank()) {
                Text(
                    "Nota: ${reserva.notas}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) {
                OutlinedButton(onClick = onRechazar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                    Text(" Rechazar")
                }
                Button(onClick = onAprobar, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Text(" Aprobar")
                }
            }
        }
    }
}

/**
 * Escoge a qué alumno mandarle su link personal de agenda. Solo salen alumnos
 * activos con teléfono: sin número no hay a dónde mandarlo.
 */
@Composable
private fun SelectorParaLink(
    alumnos: List<AlumnoEntity>,
    onElegir: (AlumnoEntity) -> Unit,
    onCancelar: () -> Unit
) {
    val conTelefono = alumnos.filter { it.telefono.isNotBlank() }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("¿A quién le mandas el link?") },
        text = {
            if (conTelefono.isEmpty()) {
                Text(
                    "No tienes alumnos activos con teléfono. Inscríbelos " +
                        "primero para poder mandarles el link de agenda."
                )
            } else {
                Column {
                    Text(
                        "Cada alumno recibe un link distinto: solo él puede " +
                            "usarlo y solo le muestra las categorías que tiene " +
                            "asignadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 12.dp)) {
                        items(conTelefono, key = { it.id }) { alumno ->
                            TextButton(
                                onClick = { onElegir(alumno) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(alumno.nombre, fontWeight = FontWeight.Medium)
                                    Text(
                                        categoriasTexto(alumno),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCancelar) { Text("Cerrar") } }
    )
}

/** "🚗 B1 · 🏍 A2", o el aviso de que todavía no tiene categoría asignada. */
private fun categoriasTexto(alumno: AlumnoEntity): String {
    val partes = buildList {
        if (alumno.categoriaCarro.isNotBlank()) add("🚗 ${alumno.categoriaCarro}")
        if (alumno.categoriaMoto.isNotBlank()) add("🏍 ${alumno.categoriaMoto}")
    }
    return if (partes.isEmpty()) "Sin categoría asignada — verá carro y moto"
    else partes.joinToString("  ·  ")
}

/**
 * El teléfono de la reserva no coincidió con ningún alumno (escribió el número
 * distinto, o lo apartó un familiar). El instructor escoge a quién asignarla.
 */
@Composable
private fun SelectorAlumno(
    reserva: ReservaPendiente,
    candidatos: List<AlumnoEntity>,
    onElegir: (AlumnoEntity) -> Unit,
    onCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("¿De quién es esta reserva?") },
        text = {
            Column {
                Text(
                    "\"${reserva.nombre}\" (${reserva.telefono}) no coincide " +
                        "con ningún alumno registrado. Escoge a quién " +
                        "corresponde la clase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 12.dp)) {
                    items(candidatos, key = { it.id }) { alumno ->
                        TextButton(
                            onClick = { onElegir(alumno) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(alumno.nombre, fontWeight = FontWeight.Medium)
                                if (alumno.telefono.isNotBlank()) {
                                    Text(
                                        alumno.telefono,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar") }
        }
    )
}
