package com.carlostamayo.clasealvolante.ui.horario

import androidx.compose.material.icons.rounded.Edit
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import com.carlostamayo.clasealvolante.ui.common.SelectorCapsula
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasHorario
import com.carlostamayo.clasealvolante.data.repository.DisponibilidadRepository
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva
import com.carlostamayo.clasealvolante.domain.agenda.ModoOferta
import com.carlostamayo.clasealvolante.domain.agenda.SlotDisponible
import com.carlostamayo.clasealvolante.ui.calendario.MesCalendario
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Día para el que se está agregando una franja nueva. */
/** Franja que se está agregando, o editando si trae la [original]. */
internal data class AgregandoFranja(val dia: DayOfWeek, val original: FranjaHoraria? = null)

/**
 * Pantalla de horarios, en dos pestañas:
 *
 *  - **Calendario**: lo que el alumno ve hoy en la página de reservas, día por
 *    día y ya cruzado con Pico y Placa y con las clases agendadas.
 *  - **Mis horarios**: en qué horas atiende el instructor cada día. Fuera de
 *    estas franjas no se ofrece nada.
 *
 * Cada cambio en la segunda pestaña republica la disponibilidad y refresca la
 * primera, para que el instructor vea el efecto de inmediato.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HorarioScreen(
    preferencias: PreferenciasHorario,
    disponibilidad: DisponibilidadRepository,
    onVolver: () -> Unit
) {
    val horario by preferencias.horario.collectAsState()
    val margen by preferencias.margenMinutos.collectAsState()
    val minutosPorClase by preferencias.minutosPorClase.collectAsState()
    val modoPorTipo by preferencias.modoPorTipo.collectAsState()
    val pasoInicio by preferencias.pasoInicioMinutos.collectAsState()
    val minClases by preferencias.minClasesPorReserva.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pestana by remember { mutableIntStateOf(0) }
    var agregando by remember { mutableStateOf<AgregandoFranja?>(null) }
    var copiando by remember { mutableStateOf<DayOfWeek?>(null) }

    // Slots calculados para la vista de calendario. Se recalculan cuando cambia
    // el horario, el margen o la duración de la clase, que es justo cuando el
    // resultado puede variar.
    var slots by remember { mutableStateOf<List<SlotDisponible>>(emptyList()) }
    var calculando by remember { mutableStateOf(true) }
    LaunchedEffect(horario, margen, minutosPorClase, modoPorTipo, pasoInicio, minClases) {
        calculando = true
        slots = disponibilidad.calcular()
        calculando = false
    }

    /** Guarda y republica: la web tiene que reflejar el cambio de inmediato. */
    fun guardarYPublicar(accion: () -> Unit, mensaje: String) {
        accion()
        scope.launch {
            runCatching { disponibilidad.publicar() }
            snackbar.showSnackbar(mensaje)
        }
    }

    agregando?.let { estado ->
        FranjaDialog(
            dia = estado.dia,
            minutosPorClase = minutosPorClase,
            minClases = minClases,
            inicial = estado.original,
            onConfirmar = { franja ->
                agregando = null
                guardarYPublicar(
                    accion = {
                        // Al editar, la nueva reemplaza a la original en su lugar.
                        val otras = horario.franjasDe(estado.dia) - setOfNotNull(estado.original)
                        preferencias.guardarDia(estado.dia, otras + franja)
                    },
                    mensaje = if (estado.original == null) "Horario actualizado" else "Franja cambiada"
                )
            },
            onCancelar = { agregando = null }
        )
    }

    copiando?.let { origen ->
        AlertDialog(
            onDismissRequest = { copiando = null },
            title = { Text("Copiar horario") },
            text = {
                Text(
                    "Se va a aplicar el horario de " +
                        "${HorarioSemanal.NOMBRES_DIA[origen]} a todos los demás " +
                        "días que ya tengan franjas. Los días libres siguen libres."
                )
            },
            confirmButton = {
                Button(onClick = {
                    copiando = null
                    guardarYPublicar(
                        accion = { copiarATodos(preferencias, horario, origen) },
                        mensaje = "Horario copiado a los demás días"
                    )
                }) { Text("Copiar") }
            },
            dismissButton = {
                TextButton(onClick = { copiando = null }) { Text("Cancelar") }
            }
        )
    }

    PantallaConCabecera(
        titulo = "Agenda y horarios",
        tema = TemaCabecera.HORARIO,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver"
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SelectorCapsula(
                opciones = listOf(0, 1),
                elegida = pestana,
                onElegir = { pestana = it },
                texto = { if (it == 0) "Calendario" else "Mis horarios" },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (pestana == 0) {
                PestanaCalendario(slots = slots, calculando = calculando)
            } else {
                PestanaHorarios(
                    horario = horario,
                    margen = margen,
                    minutosPorClase = minutosPorClase,
                    modoPorTipo = modoPorTipo,
                    onModo = { tipo, modo ->
                        guardarYPublicar(
                            accion = { preferencias.guardarModo(tipo, modo) },
                            mensaje = "Listo, se actualizó qué clases ofreces"
                        )
                    },
                    onAgregarFranja = { agregando = AgregandoFranja(it) },
                    onEditarFranja = { dia, franja -> agregando = AgregandoFranja(dia, franja) },
                    onEliminarFranja = { dia, franja ->
                        guardarYPublicar(
                            accion = {
                                preferencias.guardarDia(
                                    dia,
                                    horario.franjasDe(dia).filterNot { it == franja }
                                )
                            },
                            mensaje = "Franja eliminada"
                        )
                    },
                    onCopiar = { copiando = it },
                    onMargen = { opcion ->
                        guardarYPublicar(
                            accion = { preferencias.guardarMargenMinutos(opcion) },
                            mensaje = "Margen actualizado"
                        )
                    },
                    onMinutosPorClase = { opcion ->
                        guardarYPublicar(
                            accion = { preferencias.guardarMinutosPorClase(opcion) },
                            mensaje = "Duración actualizada: clases de ${etiquetaDuracion(opcion)}"
                        )
                    },
                    pasoInicio = pasoInicio,
                    onPasoInicio = { opcion ->
                        guardarYPublicar(
                            accion = { preferencias.guardarPasoInicioMinutos(opcion) },
                            mensaje = "Listo: ${etiquetaPasoInicio(opcion).lowercase()}"
                        )
                    },
                    minClases = minClases,
                    onMinClases = { opcion ->
                        guardarYPublicar(
                            accion = { preferencias.guardarMinClasesPorReserva(opcion) },
                            mensaje = "Listo: mínimo ${etiquetaMinClases(opcion)} por reserva"
                        )
                    }
                )
            }
        }
    }
}

// -----------------------------------------------------------------
// Pestaña 1: calendario con los bloques que ve el alumno
// -----------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PestanaHorarios(
    horario: HorarioSemanal,
    margen: Int,
    minutosPorClase: Int,
    modoPorTipo: Map<TipoVehiculo, ModoOferta>,
    onModo: (TipoVehiculo, ModoOferta) -> Unit,
    onAgregarFranja: (DayOfWeek) -> Unit,
    onEditarFranja: (DayOfWeek, FranjaHoraria) -> Unit,
    onEliminarFranja: (DayOfWeek, FranjaHoraria) -> Unit,
    onCopiar: (DayOfWeek) -> Unit,
    onMargen: (Int) -> Unit,
    onMinutosPorClase: (Int) -> Unit,
    pasoInicio: Int = HorarioSemanal.PASO_INICIO_PREDETERMINADO,
    onPasoInicio: (Int) -> Unit = {},
    minClases: Int = LimitesReserva.MIN_CLASES_POR_RESERVA,
    onMinClases: (Int) -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Cómo funciona",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Dentro de cada franja se ofrecen clases de " +
                            "$minutosPorClase minutos. Un alumno " +
                            "aparta mínimo ${etiquetaMinClases(minClases)} " +
                            "(${LimitesReserva.duracionTexto(minClases, minutosPorClase)}), " +
                            "y puede apartar todas las que quepan en la " +
                            "franja y en su paquete, sin dejarte huecos donde no " +
                            "quepa otra reserva. Un día sin franjas es día libre.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Qué clases ofreces", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Lo normal es salir en carro y sacar la moto solo los " +
                            "días en que el carro tiene Pico y Placa. Con " +
                            "\"Solo de respaldo\" la moto aparece únicamente " +
                            "esos días.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(TipoVehiculo.CARRO, TipoVehiculo.MOTO).forEach { tipo ->
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (tipo == TipoVehiculo.MOTO) "🏍 Moto" else "🚗 Carro",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ModoOferta.entries.forEach { modo ->
                                val actual = modoPorTipo[tipo] ?: ModoOferta.SIEMPRE
                                FilterChip(
                                    selected = modo == actual,
                                    onClick = { if (modo != actual) onModo(tipo, modo) },
                                    label = { Text(etiquetaModo(modo)) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        avisoModos(modoPorTipo),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Duración de cada clase", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Es la unidad con la que el alumno aparta. Aplica a las " +
                            "clases que se agenden de aquí en adelante: las que ya " +
                            "están en el calendario conservan su duración.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    SelectorDuracionClase(minutosPorClase, onMinutosPorClase)
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Mínimo de clases por reserva", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Lo menos que un alumno puede apartar desde su link. " +
                            "Tampoco se le ofrecen horas que te dejen un hueco " +
                            "más corto que esto entre dos clases. Cuando agendas " +
                            "tú, puedes poner las que quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LimitesReserva.OPCIONES_MIN_CLASES.forEach { opcion ->
                            FilterChip(
                                selected = opcion == minClases,
                                onClick = { if (opcion != minClases) onMinClases(opcion) },
                                label = { Text(etiquetaMinClases(opcion)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Con ${etiquetaMinClases(minClases)} de ${etiquetaDuracion(minutosPorClase)}: " +
                            "la reserva más corta es de " +
                            "${LimitesReserva.duracionTexto(minClases, minutosPorClase)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Horas de inicio", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "A qué horas puede arrancar una clase que el alumno " +
                            "aparta desde su link. Cuando agendas tú, puedes " +
                            "poner la hora que quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HorarioSemanal.OPCIONES_PASO_INICIO.forEach { opcion ->
                            FilterChip(
                                selected = opcion == pasoInicio,
                                onClick = { if (opcion != pasoInicio) onPasoInicio(opcion) },
                                label = { Text(etiquetaPasoInicio(opcion)) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        ejemploPasoInicio(pasoInicio),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Margen entre alumnos", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tiempo que te dejamos libre después de cada clase " +
                            "para desplazarte al siguiente alumno.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PreferenciasHorario.OPCIONES_MARGEN.forEach { opcion ->
                            FilterChip(
                                selected = opcion == margen,
                                onClick = {
                                    if (opcion != margen) onMargen(opcion)
                                },
                                label = {
                                    Text(if (opcion == 0) "Sin margen" else "$opcion min")
                                }
                            )
                        }
                    }
                }
            }
        }

        items(DIAS_EN_ORDEN, key = { it.name }) { dia ->
            DiaCard(
                dia = dia,
                franjas = horario.franjasDe(dia),
                minutosPorClase = minutosPorClase,
                onAgregar = { onAgregarFranja(dia) },
                onEditar = { onEditarFranja(dia, it) },
                onEliminar = { onEliminarFranja(dia, it) },
                onCopiar = { onCopiar(dia) }
            )
        }
    }
}

/** 1 → "1 clase", 2 → "2 clases". */
internal fun etiquetaMinClases(clases: Int): String =
    if (clases == 1) "1 clase" else "$clases clases"

internal fun etiquetaPasoInicio(minutos: Int): String = when (minutos) {
    0 -> "Lo más pegado posible"
    60 -> "Solo en punto"
    30 -> "En punto y media"
    else -> "Cada $minutos min"
}

/** Qué va a ver el alumno con cada opción. */
internal fun ejemploPasoInicio(minutos: Int): String = when (minutos) {
    0 -> "Ejemplo: si una clase termina a las 11:15, la siguiente se ofrece " +
        "desde las 11:15 (más el margen). No se pierde ni un minuto."
    60 -> "El alumno solo ve 10:00, 11:00, 12:00… y, si una clase termina " +
        "a las 10:15, también 10:15 para no perder ese rato."
    30 -> "El alumno ve 10:00, 10:30, 11:00, 11:30… y, si una clase termina " +
        "a las 10:15, también 10:15 para no perder ese rato."
    else -> "El alumno ve 10:00, 10:15, 10:30, 10:45…"
}

internal fun etiquetaModo(modo: ModoOferta): String = when (modo) {
    ModoOferta.SIEMPRE -> "Siempre"
    ModoOferta.SOLO_DE_RESPALDO -> "Solo de respaldo"
    ModoOferta.NUNCA -> "Nunca"
}

/**
 * Traduce la combinación elegida a una frase concreta. Sin esto, "solo de
 * respaldo" en ambos tipos (o "nunca" en los dos) deja al instructor sin saber
 * qué va a ver el alumno.
 */
internal fun avisoModos(modoPorTipo: Map<TipoVehiculo, ModoOferta>): String {
    val carro = modoPorTipo[TipoVehiculo.CARRO] ?: ModoOferta.SIEMPRE
    val moto = modoPorTipo[TipoVehiculo.MOTO] ?: ModoOferta.SIEMPRE
    if (carro == ModoOferta.NUNCA && moto == ModoOferta.NUNCA) {
        return "⚠️ Así no se ofrece ninguna clase por la web. Tendrás que " +
            "agendar todo a mano."
    }
    // Sin ningún tipo "Siempre", los de respaldo son los que quedan mandando:
    // se ofrecen todos los días que puedan circular.
    if (carro != ModoOferta.SIEMPRE && moto != ModoOferta.SIEMPRE) {
        return "Como ninguno está en \"Siempre\", los de respaldo se ofrecen " +
            "todos los días en que el vehículo pueda circular."
    }
    return when {
        carro == ModoOferta.SIEMPRE && moto == ModoOferta.SOLO_DE_RESPALDO ->
            "El alumno ve carro todos los días que puedas salir, y moto solo " +
                "los días en que todos tus carros tengan Pico y Placa."
        moto == ModoOferta.SIEMPRE && carro == ModoOferta.SOLO_DE_RESPALDO ->
            "El alumno ve moto todos los días, y carro solo los días en que " +
                "no puedas sacar la moto."
        carro == ModoOferta.SIEMPRE && moto == ModoOferta.SIEMPRE ->
            "El alumno ve carro y moto el mismo día y escoge cuál quiere."
        carro == ModoOferta.NUNCA ->
            "Solo se ofrecen clases de moto por la web."
        else -> "Solo se ofrecen clases de carro por la web."
    }
}

internal val DIAS_EN_ORDEN = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
)

internal val FMT_LARGO: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "CO"))
internal val FMT_CORTO: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d 'de' MMMM", Locale("es", "CO"))

/**
 * Aplica las franjas de [origen] a los demás días que YA tenían franjas. Los
 * días libres se respetan: copiar un horario no debería hacer trabajar al
 * instructor un día que había marcado como descanso.
 */
internal fun copiarATodos(
    preferencias: PreferenciasHorario,
    horario: HorarioSemanal,
    origen: DayOfWeek
) {
    val franjas = horario.franjasDe(origen)
    if (franjas.isEmpty()) return
    DIAS_EN_ORDEN
        .filter { it != origen && horario.franjasDe(it).isNotEmpty() }
        .forEach { preferencias.guardarDia(it, franjas) }
}

@Composable
internal fun DiaCard(
    dia: DayOfWeek,
    franjas: List<FranjaHoraria>,
    minutosPorClase: Int,
    onAgregar: () -> Unit,
    onEliminar: (FranjaHoraria) -> Unit,
    onCopiar: () -> Unit,
    /** Toca la franja (o el lápiz) para cambiar sus horas sin borrarla. */
    onEditar: (FranjaHoraria) -> Unit = {}
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    HorarioSemanal.NOMBRES_DIA[dia] ?: dia.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (franjas.isNotEmpty()) {
                    IconButton(onClick = onCopiar) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copiar este horario a los demás días",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onAgregar) {
                    Icon(Icons.Rounded.Add, contentDescription = "Agregar franja")
                }
            }

            if (franjas.isEmpty()) {
                Text(
                    "Día libre — no se ofrecen clases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            franjas.forEach { franja ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onEditar(franja) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(textoFranja(franja))
                        Text(
                            "Caben ${cuantasClases(franja, minutosPorClase)} clases de " +
                                "$minutosPorClase min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onEditar(franja) }) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Cambiar franja de ${textoFranja(franja)}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onEliminar(franja) }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Eliminar franja",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/**
 * Cuántas clases entran en la franja si estuviera totalmente libre. Es una
 * referencia para el instructor: el número real depende de lo ya agendado y
 * del margen entre alumnos.
 */
internal fun cuantasClases(franja: FranjaHoraria, minutosPorClase: Int): Int =
    franja.duracionMinutos / minutosPorClase

internal fun textoFranja(franja: FranjaHoraria): String =
    "${hora12(franja.inicio)} a ${hora12(franja.fin)}"

internal fun hora12(hora: LocalTime): String {
    val h12 = when {
        hora.hour == 0 -> 12
        hora.hour > 12 -> hora.hour - 12
        else -> hora.hour
    }
    val sufijo = if (hora.hour < 12) "a. m." else "p. m."
    return "$h12:${hora.minute.toString().padStart(2, '0')} $sufijo"
}
