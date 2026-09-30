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
    val festivos = FestivosColombia.festivosDe(mesActual.year)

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

        // Cuadrícula 6 filas × 7 días
        val primerDia = mesActual.atDay(1)
        // Número de "huecos" antes del 1 (lunes=0, domingo=6)
        val offset = (primerDia.dayOfWeek.value + 6) % 7
        val diasEnMes = mesActual.lengthOfMonth()
        val totalCeldas = 42
        var celda = 0
        repeat(6) { fila ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val numero = celda - offset + 1
                    if (celda < offset || numero > diasEnMes) {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val fecha = mesActual.atDay(numero)
                        CeldaDia(
                            fecha = fecha,
                            esSeleccionado = fecha == diaSeleccionado,
                            tieneClases = fecha in diasConClases,
                            estaBloqueado = fecha in diasBloqueados,
                            esFestivo = festivos.containsKey(fecha),
                            onClick = { onSeleccionDia(fecha) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    celda++
                }
            }
            if (celda >= totalCeldas) return@repeat
        }
    }
}

@Composable
private fun CeldaDia(
    fecha: LocalDate,
    esSeleccionado: Boolean,
    tieneClases: Boolean,
    estaBloqueado: Boolean,
    esFestivo: Boolean,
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
