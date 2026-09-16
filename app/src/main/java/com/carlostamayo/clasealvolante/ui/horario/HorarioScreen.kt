package com.carlostamayo.clasealvolante.ui.horario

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
private data class AgregandoFranja(val dia: DayOfWeek)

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
    val modoPorTipo by preferencias.modoPorTipo.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pestana by remember { mutableIntStateOf(0) }
    var agregando by remember { mutableStateOf<AgregandoFranja?>(null) }
    var copiando by remember { mutableStateOf<DayOfWeek?>(null) }

    // Slots calculados para la vista de calendario. Se recalculan cuando cambia
    // el horario o el margen, que es justo cuando el resultado puede variar.
    var slots by remember { mutableStateOf<List<SlotDisponible>>(emptyList()) }
    var calculando by remember { mutableStateOf(true) }
    LaunchedEffect(horario, margen, modoPorTipo) {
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
            onConfirmar = { franja ->
                agregando = null
                guardarYPublicar(
                    accion = {
                        preferencias.guardarDia(
                            estado.dia,
                            horario.franjasDe(estado.dia) + franja
                        )
                    },
                    mensaje = "Horario actualizado"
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Agenda y horarios") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = pestana) {
                Tab(
                    selected = pestana == 0,
                    onClick = { pestana = 0 },
                    text = { Text("Calendario") }
                )
                Tab(
                    selected = pestana == 1,
                    onClick = { pestana = 1 },
                    text = { Text("Mis horarios") }
                )
            }

            if (pestana == 0) {
                PestanaCalendario(slots = slots, calculando = calculando)
            } else {
                PestanaHorarios(
                    horario = horario,
                    margen = margen,
                    modoPorTipo = modoPorTipo,
                    onModo = { tipo, modo ->
                        guardarYPublicar(
                            accion = { preferencias.guardarModo(tipo, modo) },
                            mensaje = "Listo, se actualizó qué clases ofreces"
                        )
                    },
                    onAgregarFranja = { agregando = AgregandoFranja(it) },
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
                    }
                )
            }
        }
    }
}

// -----------------------------------------------------------------
// Pestaña 1: calendario con los bloques que ve el alumno
// -----------------------------------------------------------------

@Composable
private fun PestanaCalendario(
    slots: List<SlotDisponible>,
    calculando: Boolean
) {
    val hoy = remember { LocalDate.now() }
    var mes by remember { mutableStateOf(YearMonth.from(hoy)) }
    var diaSeleccionado by remember { mutableStateOf(hoy) }

    val porDia = remember(slots) { slots.groupBy { it.fecha } }
    val ultimoDia = remember { hoy.plusDays(DisponibilidadRepository.DIAS_PUBLICADOS.toLong()) }
    val delDia = porDia[diaSeleccionado].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                MesCalendario(
                    mesActual = mes,
                    diaSeleccionado = diaSeleccionado,
                    // El punto marca los días que tienen cupo disponible.
                    diasConClases = porDia.keys,
                    onMesAnterior = { mes = mes.minusMonths(1) },
                    onMesSiguiente = { mes = mes.plusMonths(1) },
                    onSeleccionDia = { diaSeleccionado = it }
                )
            }
        }

        item {
            Text(
                "El punto marca los días con cupo libre. Solo se publican los " +
                    "próximos ${DisponibilidadRepository.DIAS_PUBLICADOS} días " +
                    "(hasta el ${FMT_CORTO.format(ultimoDia)}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Text(
                FMT_LARGO.format(diaSeleccionado).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (calculando) {
            item { Text("Calculando disponibilidad…") }
            return@LazyColumn
        }

        if (delDia.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        motivoSinCupo(diaSeleccionado, hoy, ultimoDia),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            return@LazyColumn
        }

        // Carro y moto van separados: el alumno escoge uno u otro, y el Pico y
        // Placa puede dejar libre solo uno de los dos.
        for (tipo in listOf(TipoVehiculo.CARRO, TipoVehiculo.MOTO)) {
            val delTipo = delDia.filter { it.tipo == tipo }.sortedBy { it.inicio }
            if (delTipo.isEmpty()) continue

            item {
                Text(
                    (if (tipo == TipoVehiculo.MOTO) "🏍 Moto" else "🚗 Carro") +
                        " · ${delTipo.first().placa}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(delTipo, key = { "${tipo.name}-${it.inicio}" }) { slot ->
                SlotCard(slot)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SlotCard(slot: SlotDisponible) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    hora12(slot.inicio),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Puede apartar de ${LimitesReserva.MIN_CLASES_POR_RESERVA} a " +
                        "${slot.maxClases} clases " +
                        "(${LimitesReserva.duracionTexto(LimitesReserva.MIN_CLASES_POR_RESERVA)}" +
                        " a ${LimitesReserva.duracionTexto(slot.maxClases)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "hasta ${hora12(slot.inicio.plusMinutes(
                    (slot.maxClases * HorarioSemanal.MINUTOS_POR_CLASE).toLong()
                ))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Explica por qué un día no tiene cupo. Distinguir el motivo evita que el
 * instructor crea que la app está fallando cuando en realidad el día está
 * fuera de la ventana o es su día de descanso.
 */
private fun motivoSinCupo(dia: LocalDate, hoy: LocalDate, ultimoDia: LocalDate): String = when {
    dia.isBefore(hoy) -> "Ese día ya pasó."
    dia.isAfter(ultimoDia) ->
        "Ese día todavía no se publica. La página de reservas muestra los " +
            "próximos ${DisponibilidadRepository.DIAS_PUBLICADOS} días."
    else ->
        "Sin cupo ese día. Puede ser porque es tu día libre, porque ya tienes " +
            "las clases agendadas, porque tus vehículos están en Pico y Placa, " +
            "o porque queda muy poco tiempo (se necesitan " +
            "${DisponibilidadRepository.ANTICIPACION_MINIMA_HORAS} horas de " +
            "anticipación)."
}

// -----------------------------------------------------------------
// Pestaña 2: configuración de las franjas
// -----------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PestanaHorarios(
    horario: HorarioSemanal,
    margen: Int,
    modoPorTipo: Map<TipoVehiculo, ModoOferta>,
    onModo: (TipoVehiculo, ModoOferta) -> Unit,
    onAgregarFranja: (DayOfWeek) -> Unit,
    onEliminarFranja: (DayOfWeek, FranjaHoraria) -> Unit,
    onCopiar: (DayOfWeek) -> Unit,
    onMargen: (Int) -> Unit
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
                            "${HorarioSemanal.MINUTOS_POR_CLASE} minutos. Un alumno " +
                            "aparta mínimo ${LimitesReserva.MIN_CLASES_POR_RESERVA} " +
                            "clases seguidas " +
                            "(${LimitesReserva.duracionTexto(
                                LimitesReserva.MIN_CLASES_POR_RESERVA
                            )}) y máximo " +
                            "${LimitesReserva.MAX_CLASES_POR_DIA} en un día " +
                            "(${LimitesReserva.duracionTexto(
                                LimitesReserva.MAX_CLASES_POR_DIA
                            )}), y puede tener reservas en máximo " +
                            "${LimitesReserva.MAX_DIAS_CON_RESERVA} días a la vez. " +
                            "Un día sin franjas es día libre.",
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
                    Text("Margen entre alumnos", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tiempo que te dejamos libre después de cada clase " +
                            "para desplazarte al siguiente alumno.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                onAgregar = { onAgregarFranja(dia) },
                onEliminar = { onEliminarFranja(dia, it) },
                onCopiar = { onCopiar(dia) }
            )
        }
    }
}

private fun etiquetaModo(modo: ModoOferta): String = when (modo) {
    ModoOferta.SIEMPRE -> "Siempre"
    ModoOferta.SOLO_DE_RESPALDO -> "Solo de respaldo"
    ModoOferta.NUNCA -> "Nunca"
}

/**
 * Traduce la combinación elegida a una frase concreta. Sin esto, "solo de
 * respaldo" en ambos tipos (o "nunca" en los dos) deja al instructor sin saber
 * qué va a ver el alumno.
 */
private fun avisoModos(modoPorTipo: Map<TipoVehiculo, ModoOferta>): String {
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

private val DIAS_EN_ORDEN = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
)

private val FMT_LARGO: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "CO"))
private val FMT_CORTO: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d 'de' MMMM", Locale("es", "CO"))

/**
 * Aplica las franjas de [origen] a los demás días que YA tenían franjas. Los
 * días libres se respetan: copiar un horario no debería hacer trabajar al
 * instructor un día que había marcado como descanso.
 */
private fun copiarATodos(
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
private fun DiaCard(
    dia: DayOfWeek,
    franjas: List<FranjaHoraria>,
    onAgregar: () -> Unit,
    onEliminar: (FranjaHoraria) -> Unit,
    onCopiar: () -> Unit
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
                            Icons.Filled.ContentCopy,
                            contentDescription = "Copiar este horario a los demás días",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onAgregar) {
                    Icon(Icons.Filled.Add, contentDescription = "Agregar franja")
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
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(textoFranja(franja))
                        Text(
                            "Caben ${cuantasClases(franja)} clases de " +
                                "${HorarioSemanal.MINUTOS_POR_CLASE} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onEliminar(franja) }) {
                        Icon(
                            Icons.Filled.Delete,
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
private fun cuantasClases(franja: FranjaHoraria): Int =
    franja.duracionMinutos / HorarioSemanal.MINUTOS_POR_CLASE

private fun textoFranja(franja: FranjaHoraria): String =
    "${hora12(franja.inicio)} a ${hora12(franja.fin)}"

private fun hora12(hora: LocalTime): String {
    val h12 = when {
        hora.hour == 0 -> 12
        hora.hour > 12 -> hora.hour - 12
        else -> hora.hour
    }
    val sufijo = if (hora.hour < 12) "a. m." else "p. m."
    return "$h12:${hora.minute.toString().padStart(2, '0')} $sufijo"
}

/**
 * Pide inicio y fin en dos pasos con el mismo [TimePicker]. Valida que la
 * franja quede al derecho y que quepa por lo menos la reserva mínima.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FranjaDialog(
    dia: DayOfWeek,
    onConfirmar: (FranjaHoraria) -> Unit,
    onCancelar: () -> Unit
) {
    var inicio by remember { mutableStateOf<LocalTime?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // Un solo estado para los dos pasos: al pasar a "fin" el reloj arranca
    // donde quedó el inicio, que es justo lo que se quiere ajustar.
    val estado = rememberTimePickerState(
        initialHour = 7,
        initialMinute = 0,
        is24Hour = false
    )

    val minimoMinutos =
        LimitesReserva.MIN_CLASES_POR_RESERVA * HorarioSemanal.MINUTOS_POR_CLASE
    val nombreDia = HorarioSemanal.NOMBRES_DIA[dia] ?: dia.name

    AlertDialog(
        onDismissRequest = onCancelar,
        title = {
            Text(
                if (inicio == null) "$nombreDia: ¿a qué hora empiezas?"
                else "$nombreDia: ¿a qué hora terminas?"
            )
        },
        text = {
            Column {
                inicio?.let {
                    Text(
                        "Empiezas a las ${hora12(it)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                }
                TimePicker(state = estado)
                error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val elegida = LocalTime.of(estado.hour, estado.minute)
                val yaTieneInicio = inicio
                if (yaTieneInicio == null) {
                    inicio = elegida
                    error = null
                    return@Button
                }
                val franja = FranjaHoraria(yaTieneInicio, elegida)
                // Una franja donde no cabe la reserva mínima no le sirve a nadie.
                if (franja.duracionMinutos < minimoMinutos) {
                    error = "La franja debe durar al menos " +
                        "${LimitesReserva.duracionTexto(
                            LimitesReserva.MIN_CLASES_POR_RESERVA
                        )} (la reserva más corta)."
                    return@Button
                }
                onConfirmar(franja)
            }) {
                Text(if (inicio == null) "Siguiente" else "Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}
