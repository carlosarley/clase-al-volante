package com.carlostamayo.clasealvolante.ui.calendario

import com.carlostamayo.clasealvolante.ui.horario.textoFranja
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Schedule
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.saveable.rememberSaveable
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.platform.LocalContext
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.AccionesContacto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.DisponibilidadRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoChoque
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarioScreen(
    sesionRepo: SesionRepository,
    alumnoRepo: AlumnoRepository,
    vehiculoRepo: VehiculoRepository,
    onTomarEvidencia: (Long) -> Unit,
    prefsContacto: PreferenciasContacto,
    /** Texto del "Recordar clase" (editable y apagable en Mi cuenta). */
    mensajes: PreferenciasMensajes,
    prefsDiasBloqueados: PreferenciasDiasBloqueados,
    disponibilidad: DisponibilidadRepository,
    /** Ciudad del instructor: se le agrega a la dirección al abrir el mapa. */
    ciudad: String = "",
    /** Tu horario de trabajo: se sombrea en la vista de semana. */
    horario: HorarioSemanal = HorarioSemanal(emptyMap())
) {
    val vm: CalendarioViewModel = viewModel(
        factory = CalendarioViewModel.factory(
            sesionRepo, alumnoRepo, vehiculoRepo, prefsDiasBloqueados, disponibilidad
        )
    )
    val contacto = rememberContactoLauncher(prefsContacto, ciudad)
    val sesiones by vm.sesiones.collectAsState(initial = emptyList())
    // Para avisarle al alumno apenas se le agenda una clase.
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())

    var mesActual by remember { mutableStateOf(YearMonth.now()) }
    var diaSel by remember { mutableStateOf(LocalDate.now()) }
    var verSemana by rememberSaveable { mutableStateOf(false) }
    var lunes by remember { mutableStateOf(lunesDe(LocalDate.now())) }
    var mostrarFormulario by remember { mutableStateOf(false) }
    var sesionAEditar by remember { mutableStateOf<SesionEntity?>(null) }
    var sesionAConfirmarCancelar by remember { mutableStateOf<SesionConDetalle?>(null) }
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
    val bloqueados by vm.diasBloqueados.collectAsState()
    val diaBloqueado = diaSel in bloqueados
    val rangosCongelados by vm.rangosCongelados.collectAsState()
    var congelandoHoras by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(vm.aviso) {
        vm.aviso?.let {
            snackbar.showSnackbar(it)
            vm.avisoMostrado()
        }
    }

    PantallaConCabecera(
        titulo = "Calendario de clases",
        tema = TemaCabecera.CALENDARIO,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { mostrarFormulario = true },
                modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.CALENDARIO_AGENDAR)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Agendar clase")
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
                SingleChoiceSegmentedButtonRow(
                    Modifier.fillMaxWidth().objetivoRecorrido(ObjetivoRecorrido.CALENDARIO_VISTA)
                ) {
                    SegmentedButton(
                        selected = !verSemana,
                        onClick = { verSemana = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Mes") }
                    SegmentedButton(
                        selected = verSemana,
                        onClick = {
                            verSemana = true
                            lunes = lunesDe(diaSel)
                        },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Semana") }
                }
            }
            if (verSemana) item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    SemanaCalendario(
                        lunes = lunes,
                        hoy = LocalDate.now(),
                        diaSeleccionado = diaSel,
                        horario = horario,
                        sesiones = sesiones,
                        diasBloqueados = bloqueados,
                        onSemanaAnterior = { lunes = lunes.minusWeeks(1) },
                        onSemanaSiguiente = { lunes = lunes.plusWeeks(1) },
                        onSeleccionDia = {
                            diaSel = it
                            mesActual = YearMonth.from(it)
                        }
                    )
                }
            } else item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    MesCalendario(
                        mesActual = mesActual,
                        diaSeleccionado = diaSel,
                        diasConClases = diasConClases,
                        diasBloqueados = bloqueados,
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
                Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.CALENDARIO_DIA)) {
                    CabeceraDiaSeleccionado(
                        dia = diaSel,
                        nombreFestivo = nombreFestivo,
                        cantidadClases = sesionesDelDia.size,
                        bloqueado = diaBloqueado,
                        onAlternarBloqueo = { vm.alternarBloqueo(diaSel) },
                        rangosCongelados = rangosCongelados[diaSel].orEmpty(),
                        onCongelarHoras = { congelandoHoras = true }
                    )
                }
            }
            if (sesionesDelDia.isEmpty()) {
                item {
                    EmptyState(
                        icono = Icons.Rounded.Event,
                        titulo = "Día libre",
                        descripcion = "No tienes clases este día. Toca + para agendar una.",
                        accion = EmptyStateAccion(
                            texto = "Agendar clase",
                            icono = Icons.Rounded.Add,
                            onClick = { mostrarFormulario = true }
                        )
                    )
                }
            } else {
                items(sesionesDelDia, key = { it.sesion.id }) { detalle ->
                    SesionCard(
                        detalle = detalle,
                        contacto = contacto,
                        mensajes = mensajes,
                        onTomarEvidencia = { onTomarEvidencia(detalle.sesion.id) },
                        onEditar = { sesionAEditar = detalle.sesion },
                        onCancelar = { sesionAConfirmarCancelar = detalle },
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

    if (congelandoHoras) {
        CongelarHorasDialog(
            titulo = formatoDiaLargo.format(
                Date.from(diaSel.atStartOfDay(zona).toInstant())
            ).replaceFirstChar { it.uppercase() },
            rangos = rangosCongelados[diaSel].orEmpty(),
            sugerencia = remember(horario, diaSel) { sugerenciaCongelar(horario, diaSel) },
            onAgregar = { vm.congelarRango(diaSel, it) },
            onQuitar = { vm.descongelarRango(diaSel, it) },
            onCerrar = { congelandoHoras = false }
        )
    }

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
            onConfirmar = { nueva ->
                vm.agendar(nueva)
                mostrarFormulario = false
                // Deja escrito en WhatsApp el aviso de que quedó programada.
                alumnos.firstOrNull { it.id == nueva.alumnoId }
                    ?.takeIf { it.telefono.isNotBlank() }
                    ?.let { alumno ->
                        mensajes.confirmacion(alumno.nombre, nueva)?.let {
                            contacto.whatsApp(alumno.telefono, it)
                        }
                    }
            },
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

    sesionAConfirmarCancelar?.let { detalle ->
        var motivo by remember(detalle.sesion.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { sesionAConfirmarCancelar = null },
            title = { Text("Cancelar clase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("¿Seguro que quieres cancelar esta clase? Podrás eliminarla luego del listado.")
                    // El alumno lo ve en el historial de su página.
                    androidx.compose.material3.OutlinedTextField(
                        value = motivo,
                        onValueChange = { motivo = it.take(200) },
                        label = { Text("Motivo (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.cancelar(detalle.sesion.id, motivo)
                    sesionAConfirmarCancelar = null
                    // Deja escrito en WhatsApp el aviso de que quedó cancelada.
                    mensajes.cancelacion(detalle.alumno.nombre, detalle.sesion)?.let {
                        contacto.whatsApp(detalle.alumno.telefono, it)
                    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CabeceraDiaSeleccionado(
    dia: LocalDate,
    nombreFestivo: String?,
    cantidadClases: Int,
    bloqueado: Boolean,
    onAlternarBloqueo: () -> Unit,
    /** Rangos de horas congelados de este día. */
    rangosCongelados: List<FranjaHoraria> = emptyList(),
    /** Abre el diálogo para congelar rangos de horas; null lo esconde. */
    onCongelarHoras: (() -> Unit)? = null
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

        // Congelar el día lo saca de la página de reservas. Las clases que ya
        // estén agendadas ahí siguen en pie: esto no cancela nada.
        if (bloqueado) {
            Text(
                "❄ Día congelado: los alumnos no ven horarios libres este día. " +
                    "Si te sale una clase urgente, agéndala con +; el resto " +
                    "del día sigue congelado.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (!bloqueado && rangosCongelados.isNotEmpty()) {
            Text(
                "❄ Horas congeladas: " +
                    // Espacios que no se cortan: cada rango queda entero en su línea.
                    rangosCongelados.joinToString(", ") { textoFranja(it).replace(' ', '\u00A0') },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        FlowRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(onClick = onAlternarBloqueo) {
                Icon(
                    if (bloqueado) Icons.Rounded.LockOpen else Icons.Rounded.AcUnit,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(if (bloqueado) "Descongelar día" else "Congelar día")
            }
            // Con el día entero congelado no hay horas sueltas que congelar.
            if (onCongelarHoras != null && !bloqueado) {
                OutlinedButton(onClick = onCongelarHoras) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("Congelar horas")
                }
            }
        }
    }
}

internal val formatoHora = SimpleDateFormat("hh:mm a", Locale("es", "CO"))
internal val formatoDiaLargo = SimpleDateFormat("EEEE dd 'de' MMMM", Locale("es", "CO"))

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SesionCard(
    detalle: SesionConDetalle,
    contacto: ContactoLauncher,
    mensajes: PreferenciasMensajes,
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
            Text("$emoji ${s.tipoClase} · ${s.numeroClases} clase(s) · ${LimitesReserva.duracionTexto(s.numeroClases, s.minutosPorClase)} · ${s.ciudad}")
            detalle.vehiculo?.let { Text("Vehículo: ${it.placa} (${it.tipo})") }
            Text(
                "Estado: ${s.estado}",
                color = when (s.estado) {
                    EstadoSesion.TOMADA -> MaterialTheme.coloresApp.exito
                    EstadoSesion.CANCELADA -> MaterialTheme.colorScheme.error
                    EstadoSesion.PROGRAMADA -> MaterialTheme.colorScheme.primary
                }
            )
            if (s.estado == EstadoSesion.CANCELADA && s.motivoCancelacion.isNotBlank()) {
                Text(
                    "Motivo: ${s.motivoCancelacion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
                ) { Icon(Icons.Rounded.Call, contentDescription = "Llamar") }
                FilledIconButton(
                    onClick = { contacto.whatsApp(detalle.alumno.telefono) }
                ) { Icon(Icons.Rounded.Message, contentDescription = "WhatsApp") }
                FilledIconButton(
                    onClick = { contacto.mapas(detalle.alumno.direccion) }
                ) { Icon(Icons.Rounded.Navigation, contentDescription = "Abrir en mapa") }
                if (s.estado == EstadoSesion.PROGRAMADA) {
                    // Abre WhatsApp con el recordatorio ya redactado; el
                    // instructor solo revisa y envía. Reduce inasistencias.
                    // Si apagó el mensaje, el chat se abre vacío.
                    OutlinedButton(onClick = {
                        contacto.whatsApp(
                            detalle.alumno.telefono,
                            mensajes.recordatorio(detalle.alumno.nombre, s)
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
