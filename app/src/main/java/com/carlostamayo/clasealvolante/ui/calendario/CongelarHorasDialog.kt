package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.ui.horario.textoFranja
import java.time.LocalDate
import java.time.LocalTime

/**
 * Hora con la que arranca el formulario de congelar: el inicio de la primera
 * franja de ese día, o las 8:00 si ese día no hay horario.
 */
internal fun sugerenciaCongelar(horario: HorarioSemanal, dia: LocalDate): LocalTime =
    horario.franjasDe(dia.dayOfWeek).firstOrNull()?.inicio ?: LocalTime.of(8, 0)

/**
 * Rangos congelados de un día: el instructor escribe desde qué hora y hasta
 * qué hora no quiere que le aparten, y puede agregar varios en el mismo día
 * (de 9:00 a 10:30 y de 3:00 a 4:00 p. m.). Lo ya agendado no se toca.
 *
 * Sin rangos, abre directo el formulario para escribir el primero.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CongelarHorasDialog(
    titulo: String,
    rangos: List<FranjaHoraria>,
    sugerencia: LocalTime,
    onAgregar: (FranjaHoraria) -> Unit,
    onQuitar: (FranjaHoraria) -> Unit,
    onCerrar: () -> Unit
) {
    var escribiendo by remember { mutableStateOf(rangos.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val desde = rememberTimePickerState(
        initialHour = sugerencia.hour,
        initialMinute = sugerencia.minute,
        is24Hour = false
    )
    val hasta = rememberTimePickerState(
        initialHour = (sugerencia.hour + 1).coerceAtMost(23),
        initialMinute = sugerencia.minute,
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Congelar horas") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "$titulo. En esas horas no te pueden apartar desde la web; " +
                        "lo que ya tengas agendado sigue en pie.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                rangos.forEach { rango ->
                    FilaRango(rango = rango, onQuitar = { onQuitar(rango) })
                }
                if (escribiendo) {
                    Text("Desde", style = MaterialTheme.typography.titleSmall)
                    TimeInput(state = desde)
                    Text("Hasta", style = MaterialTheme.typography.titleSmall)
                    TimeInput(state = hasta)
                    error?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        if (rangos.isNotEmpty()) {
                            TextButton(onClick = { escribiendo = false; error = null }) {
                                Text("Volver")
                            }
                        }
                        Button(onClick = {
                            val inicio = LocalTime.of(desde.hour, desde.minute)
                            val fin = LocalTime.of(hasta.hour, hasta.minute)
                            if (fin <= inicio) {
                                error = "La hora final tiene que ser después de la inicial."
                                return@Button
                            }
                            onAgregar(FranjaHoraria(inicio, fin))
                            error = null
                            escribiendo = false
                        }) {
                            Icon(
                                Icons.Rounded.AcUnit,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text("Congelar")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { escribiendo = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Congelar otro rango")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Listo") } }
    )
}

@Composable
private fun FilaRango(rango: FranjaHoraria, onQuitar: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.AcUnit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 10.dp)
            )
            Text(
                textoFranja(rango),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onQuitar) {
                Icon(Icons.Rounded.Close, contentDescription = "Descongelar")
            }
        }
    }
}
