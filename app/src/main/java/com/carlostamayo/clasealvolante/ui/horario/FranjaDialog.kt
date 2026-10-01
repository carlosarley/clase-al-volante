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

/**
 * Pide inicio y fin en dos pasos con el mismo [TimePicker]. Valida que la
 * franja quede al derecho y que quepa por lo menos la reserva mínima.
 *
 * Con [inicial] sirve para cambiar una franja que ya existe: cada paso arranca
 * en su hora actual, así basta con aceptar la que no cambia.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FranjaDialog(
    dia: DayOfWeek,
    minutosPorClase: Int,
    onConfirmar: (FranjaHoraria) -> Unit,
    onCancelar: () -> Unit,
    inicial: FranjaHoraria? = null
) {
    var inicio by remember { mutableStateOf<LocalTime?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // Un solo estado para los dos pasos: al pasar a "fin" el reloj arranca
    // donde quedó el inicio, que es justo lo que se quiere ajustar (o en la
    // hora de fin original, si se está cambiando una franja).
    val estado = rememberTimePickerState(
        initialHour = inicial?.inicio?.hour ?: 7,
        initialMinute = inicial?.inicio?.minute ?: 0,
        is24Hour = false
    )

    val minimoMinutos =
        LimitesReserva.MIN_CLASES_POR_RESERVA * minutosPorClase
    val nombreDia = HorarioSemanal.NOMBRES_DIA[dia] ?: dia.name

    AlertDialog(
        onDismissRequest = onCancelar,
        title = {
            Text(
                if (inicio == null) "$nombreDia: ¿a qué hora ${if (inicial == null) "empiezas" else "empieza ahora"}?"
                else "$nombreDia: ¿a qué hora ${if (inicial == null) "terminas" else "termina ahora"}?"
            )
        },
        text = {
            Column {
                inicial?.let {
                    Text(
                        "Antes: de ${hora12(it.inicio)} a ${hora12(it.fin)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                }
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
                    // Al cambiar una franja, el segundo paso arranca en su fin actual.
                    inicial?.let {
                        estado.hour = it.fin.hour
                        estado.minute = it.fin.minute
                    }
                    return@Button
                }
                val franja = FranjaHoraria(yaTieneInicio, elegida)
                // Una franja donde no cabe la reserva mínima no le sirve a nadie.
                if (franja.duracionMinutos < minimoMinutos) {
                    error = "La franja debe durar al menos " +
                        "${LimitesReserva.duracionTexto(
                            LimitesReserva.MIN_CLASES_POR_RESERVA, minutosPorClase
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
