package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import java.time.LocalDate

/**
 * Horas que se pueden congelar en [dia]: las de tu horario ese día (de la hora
 * en que arranca la primera franja a la última en que todavía hay franja). Sin
 * horario ese día, de 5 a. m. a 9 p. m., para que igual se pueda congelar.
 */
internal fun horasDelDia(horario: HorarioSemanal, dia: LocalDate): List<Int> {
    val franjas = horario.franjasDe(dia.dayOfWeek)
    if (franjas.isEmpty()) return (5..21).toList()
    return franjas.flatMap { franja ->
        val hasta = if (franja.fin.minute > 0) franja.fin.hour else franja.fin.hour - 1
        (franja.inicio.hour..hasta.coerceAtLeast(franja.inicio.hour)).toList()
    }.distinct().sorted()
}

/** 13 → "1:00 – 1:59 p. m.": así se lee que congela la hora completa. */
internal fun textoHoraCongelada(hora: Int): String {
    val h12 = if (hora % 12 == 0) 12 else hora % 12
    // Espacios que no se cortan: "p. m." nunca queda partido entre dos líneas.
    val sufijo = if (hora < 12) "a. m." else "p. m."
    return "$h12:00 – $h12:59 $sufijo"
}

/**
 * Lista de horas del día con un ❄ al lado de cada una: tocar una la congela
 * (deja de ofrecerse en la web) o la descongela. Lo ya agendado no se toca.
 */
@Composable
internal fun CongelarHorasDialog(
    titulo: String,
    horas: List<Int>,
    congeladas: Set<Int>,
    onAlternar: (Int) -> Unit,
    onCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Congelar horas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "$titulo. Las horas congeladas no se ofrecen en la web; lo que " +
                        "ya tengas agendado sigue en pie.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(horas, key = { it }) { hora ->
                        FilaHora(
                            hora = hora,
                            congelada = hora in congeladas,
                            onClick = { onAlternar(hora) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Listo") } }
    )
}

@Composable
private fun FilaHora(hora: Int, congelada: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (congelada) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    textoHoraCongelada(hora),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (congelada) "Congelada" else "Disponible",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Rounded.AcUnit,
                contentDescription = if (congelada) "Descongelar" else "Congelar",
                tint = if (congelada) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
        }
    }
}
