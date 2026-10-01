package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Widget de cuadrícula mensual.
 *
 *  - Cabecera con flechas para cambiar de mes.
 *  - Marca con un punto los días que tienen clases.
 *  - Los días congelados salen tachados y en gris (no se ofrecen en la web).
 *  - Festivos colombianos en rojo (calculados con FestivosColombia).
 *  - El día seleccionado se resalta como círculo lleno.
 *  - Los huecos del principio y del final se llenan con los días del mes
 *    anterior y del siguiente, en tono suave. Tocar uno salta a ese mes
 *    (quien llama cambia [mesActual] al recibir la fecha).
 */
@Composable
fun MesCalendario(
    mesActual: YearMonth,
    diaSeleccionado: LocalDate,
    diasConClases: Set<LocalDate>,
    /** Días que el instructor congeló: no se ofrecen en la página de reservas. */
    diasBloqueados: Set<LocalDate> = emptySet(),
    onMesAnterior: () -> Unit,
    onMesSiguiente: () -> Unit,
    onSeleccionDia: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val esLocale = Locale("es", "CO")

    Column(modifier = modifier.fillMaxWidth().padding(8.dp)) {
        // Cabecera de mes
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onMesAnterior) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Mes anterior")
            }
            Text(
                text = mesActual.month
                    .getDisplayName(TextStyle.FULL, esLocale)
                    .replaceFirstChar { it.uppercase() } + " ${mesActual.year}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onMesSiguiente) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Mes siguiente")
            }
        }

        // Cabecera de días de la semana (lunes a domingo)
        Row(modifier = Modifier.fillMaxWidth()) {
            for (dow in DayOfWeek.values()) {
                val etiqueta = dow.getDisplayName(TextStyle.SHORT, esLocale)
                    .replaceFirstChar { it.uppercase() }
                Text(
                    text = etiqueta,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = if (dow == DayOfWeek.SUNDAY) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp)
                )
            }
        }

        // Semanas completas de lunes a domingo: arranca en el lunes de la
        // semana del día 1 y termina en el domingo de la semana del último.
        val celdas = celdasDelMes(mesActual)
        celdas.chunked(7).forEach { semana ->
            Row(modifier = Modifier.fillMaxWidth()) {
                semana.forEach { fecha ->
                    CeldaDia(
                        fecha = fecha,
                        esSeleccionado = fecha == diaSeleccionado,
                        tieneClases = fecha in diasConClases,
                        estaBloqueado = fecha in diasBloqueados,
                        esFestivo = FestivosColombia.nombre(fecha) != null,
                        esDeOtroMes = YearMonth.from(fecha) != mesActual,
                        onClick = { onSeleccionDia(fecha) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Fechas que muestra la cuadrícula de [mes]: semanas completas, del lunes de
 * la semana del día 1 al domingo de la semana del último día.
 */
internal fun celdasDelMes(mes: YearMonth): List<LocalDate> {
    val primero = mes.atDay(1)
    val desde = primero.minusDays(((primero.dayOfWeek.value + 6) % 7).toLong())
    val ultimo = mes.atEndOfMonth()
    val hasta = ultimo.plusDays((7 - ultimo.dayOfWeek.value).toLong())
    return generateSequence(desde) { it.plusDays(1) }.takeWhile { it <= hasta }.toList()
}

@Composable
private fun CeldaDia(
    fecha: LocalDate,
    esSeleccionado: Boolean,
    tieneClases: Boolean,
    estaBloqueado: Boolean,
    esFestivo: Boolean,
    /** Día del mes anterior o siguiente que rellena la cuadrícula. */
    esDeOtroMes: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val esDomingo = fecha.dayOfWeek == DayOfWeek.SUNDAY
    val colorTexto = when {
        esSeleccionado -> MaterialTheme.colorScheme.onPrimary
        estaBloqueado -> MaterialTheme.colorScheme.onSurfaceVariant
        esFestivo || esDomingo -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val colorFondo = when {
        esSeleccionado -> MaterialTheme.colorScheme.primary
        // Un día congelado se lee de una: fondo gris y número tachado.
        estaBloqueado -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            // Los días de otro mes se ven, pero apagados: se leen como
            // contexto y no se confunden con los del mes que se está viendo.
            .alpha(if (esDeOtroMes && !esSeleccionado) 0.38f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(colorFondo)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = fecha.dayOfMonth.toString(),
                color = colorTexto,
                fontWeight = if (esSeleccionado || esFestivo) FontWeight.Bold else FontWeight.Normal,
                textDecoration = if (estaBloqueado) TextDecoration.LineThrough else null
            )
            if (tieneClases) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (esSeleccionado) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.primary
                        )
                )
            }
        }
    }
}
