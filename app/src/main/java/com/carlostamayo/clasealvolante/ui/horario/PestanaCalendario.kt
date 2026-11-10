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

@Composable
internal fun PestanaCalendario(
    slots: List<SlotDisponible>,
    calculando: Boolean,
    /** > 0 si la agenda va por bloques: cada slot se muestra como bloque. */
    bloqueMinutos: Int = 0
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
                    onSeleccionDia = {
                        diaSeleccionado = it
                        // Un día del mes vecino lleva a ese mes.
                        mes = YearMonth.from(it)
                    }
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
                SlotCard(slot, bloqueMinutos)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
internal fun SlotCard(slot: SlotDisponible, bloqueMinutos: Int = 0) {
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
                    if (bloqueMinutos > 0) {
                        rangoHoras(slot.inicio, slot.inicio.plusMinutes(bloqueMinutos.toLong()))
                    } else {
                        hora12(slot.inicio)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    textoCantidades(slot.cantidades, slot.minutosPorClase),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // En bloques el rango ya está en el título.
            if (bloqueMinutos == 0) {
                Text(
                    "hasta ${hora12(slot.finMaximo)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** "7:00 – 8:30 a. m." o, si cruza el mediodía, "11:30 a. m. – 1:00 p. m.". */
internal fun rangoHoras(inicio: LocalTime, fin: LocalTime): String {
    val desde = hora12(inicio)
    val hasta = hora12(fin)
    val mismaMitad = (inicio.hour < 12) == (fin.hour < 12)
    return if (mismaMitad) "${desde.substringBefore(" ")} – $hasta" else "$desde – $hasta"
}

/**
 * Explica por qué un día no tiene cupo. Distinguir el motivo evita que el
 * instructor crea que la app está fallando cuando en realidad el día está
 * fuera de la ventana o es su día de descanso.
 */
internal fun motivoSinCupo(dia: LocalDate, hoy: LocalDate, ultimoDia: LocalDate): String = when {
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

/**
 * Qué puede apartar el alumno en un slot: "Puede apartar de 2 a 5 clases
 * (1 h 30 a 3 h 45)" si sirven todas, o "Puede apartar 2 o 4 clases (1 h 30
 * o 3 h)" si alguna se salta por dejar un hueco muerto.
 */
internal fun textoCantidades(cantidades: List<Int>, minutosPorClase: Int): String {
    if (cantidades.isEmpty()) return ""
    val primera = cantidades.first()
    val ultima = cantidades.last()
    fun dur(n: Int) = LimitesReserva.duracionTexto(n, minutosPorClase)
    val seguidas = cantidades.size == ultima - primera + 1
    return when {
        cantidades.size == 1 ->
            "Puede apartar $primera ${if (primera == 1) "clase" else "clases"} (${dur(primera)})"
        seguidas ->
            "Puede apartar de $primera a $ultima clases (${dur(primera)} a ${dur(ultima)})"
        else -> {
            val lista = cantidades.dropLast(1).joinToString(", ") + " o $ultima"
            val duraciones = cantidades.dropLast(1).joinToString(", ") { dur(it) } +
                " o ${dur(ultima)}"
            "Puede apartar $lista clases ($duraciones)"
        }
    }
}
