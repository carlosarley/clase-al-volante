package com.carlostamayo.clasealvolante.ui.horario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.domain.agenda.BloquesAgenda
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva

/**
 * "Horas de inicio": a qué horas arranca lo que el alumno aparta desde su
 * link. O por bloques de la reserva mínima (7:00–8:30, 8:30–10:00…), o por
 * horas del reloj.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TarjetaHorasInicio(
    horario: HorarioSemanal,
    minutosPorClase: Int,
    minClases: Int,
    margen: Int,
    porBloques: Boolean,
    onPorBloques: (Boolean) -> Unit,
    pasoInicio: Int,
    onPasoInicio: (Int) -> Unit
) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = porBloques,
                        role = Role.Switch,
                        onValueChange = onPorBloques
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Agenda por bloques", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Bloques de ${LimitesReserva.duracionTexto(minClases, minutosPorClase)} " +
                            "(${etiquetaMinClases(minClases)} de ${etiquetaDuracion(minutosPorClase)}) " +
                            "uno detrás de otro",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                // El clic lo maneja la fila entera (toggleable).
                Switch(checked = porBloques, onCheckedChange = null)
            }
            Spacer(Modifier.height(10.dp))
            if (porBloques) {
                Text(
                    ejemploBloques(horario, minClases * minutosPorClase, margen),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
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
}

/**
 * Los bloques del primer día con horario, para que el instructor vea cómo le
 * queda: "Tu lunes de 7:00 a. m. a 1:00 p. m. queda en 4 bloques: …".
 */
internal fun ejemploBloques(horario: HorarioSemanal, bloqueMinutos: Int, margen: Int): String {
    val cola = "Si un alumno aparta más clases, los bloques que siguen se " +
        "corren para empezar donde él termina."
    val dia = DIAS_EN_ORDEN.firstOrNull { horario.franjasDe(it).isNotEmpty() }
        ?: return "El alumno ve bloques uno detrás de otro desde que arranca " +
            "cada franja. $cola"
    val franja = horario.franjasDe(dia).first()
    val bloques = BloquesAgenda.deLaFranja(franja, bloqueMinutos, margen)
    val nombreDia = (HorarioSemanal.NOMBRES_DIA[dia] ?: dia.name).lowercase()
    if (bloques.isEmpty()) {
        return "⚠️ En tu $nombreDia de ${textoFranja(franja)} no cabe ningún bloque. $cola"
    }
    val lista = bloques.joinToString(", ") { "${horaCorta(it.inicio)}–${horaCorta(it.fin)}" }
    val sobra = franja.fin.toSecondOfDay() / 60 - bloques.last().fin.toSecondOfDay() / 60
    val conMargen = if (margen > 0) " (con $margen min de margen entre bloques)" else ""
    val avisoSobra = if (sobra > 0) " Al final sobran $sobra min." else ""
    return "Tu $nombreDia de ${textoFranja(franja)} queda en ${bloques.size} " +
        "${if (bloques.size == 1) "bloque" else "bloques"}$conMargen: $lista.$avisoSobra $cola"
}

/** 7:00, 1:30 (sin a. m./p. m.: en una lista de bloques estorba). */
private fun horaCorta(hora: java.time.LocalTime): String {
    val h12 = when {
        hora.hour == 0 -> 12
        hora.hour > 12 -> hora.hour - 12
        else -> hora.hour
    }
    return "$h12:${hora.minute.toString().padStart(2, '0')}"
}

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
