package com.carlostamayo.clasealvolante.ui.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private val ES_CO = Locale("es", "CO")
private val ALTO_HORA: Dp = 52.dp
private val ANCHO_HORAS: Dp = 36.dp

/** Lunes de la semana que contiene [dia]. */
internal fun lunesDe(dia: LocalDate): LocalDate =
    dia.minusDays((dia.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

/** Una clase ubicada en la grilla de la semana. */
internal data class BloqueSemana(
    val detalle: SesionConDetalle,
    val dia: LocalDate,
    val inicio: LocalTime,
    val minutos: Int,
    /** No cabe completa en ninguna franja de tu horario de ese día. */
    val fueraDeHorario: Boolean
)

/** Ubica las clases no canceladas de la semana que arranca en [lunes]. */
internal fun bloquesDeSemana(
    sesiones: List<SesionConDetalle>,
    lunes: LocalDate,
    horario: HorarioSemanal,
    zona: ZoneId = ZoneId.systemDefault()
): List<BloqueSemana> = sesiones.mapNotNull { d ->
    if (d.sesion.estado == EstadoSesion.CANCELADA) return@mapNotNull null
    val inicio = Instant.ofEpochMilli(d.sesion.fechaInicio).atZone(zona)
    val dia = inicio.toLocalDate()
    if (dia < lunes || dia > lunes.plusDays(6)) return@mapNotNull null
    val minutos = d.sesion.duracionMinutos
    BloqueSemana(
        detalle = d,
        dia = dia,
        inicio = inicio.toLocalTime(),
        minutos = minutos,
        fueraDeHorario = !horario.estaVacio() &&
            !horario.cabeEnHorario(dia.dayOfWeek, inicio.toLocalTime(), minutos)
    )
}

/**
 * Rango de horas a mostrar: tu horario de la semana y cualquier clase que se
 * salga de él, con un margen de media hora. Si no hay nada, de 6 a 18.
 */
internal fun rangoHoras(horario: HorarioSemanal, bloques: List<BloqueSemana>): IntRange {
    val inicios = DayOfWeek.entries.flatMap { horario.franjasDe(it) }.map { it.inicio.hour } +
        bloques.map { it.inicio.hour }
    val fines = DayOfWeek.entries.flatMap { horario.franjasDe(it) }
        .map { if (it.fin.minute > 0) it.fin.hour + 1 else it.fin.hour } +
        bloques.map { b ->
            val fin = b.inicio.plusMinutes(b.minutos.toLong())
            if (fin.minute > 0) fin.hour + 1 else fin.hour
        }
    val desde = inicios.minOrNull() ?: 6
    val hasta = (fines.maxOrNull() ?: 18).coerceAtLeast(desde + 1)
    return desde until hasta
}

@Composable
internal fun SemanaCalendario(
    lunes: LocalDate,
    hoy: LocalDate,
    diaSeleccionado: LocalDate,
    horario: HorarioSemanal,
    sesiones: List<SesionConDetalle>,
    diasBloqueados: Set<LocalDate>,
    onSemanaAnterior: () -> Unit,
    onSemanaSiguiente: () -> Unit,
    onSeleccionDia: (LocalDate) -> Unit
) {
    val bloques = bloquesDeSemana(sesiones, lunes, horario)
    val horas = rangoHoras(horario, bloques)
    val dias = (0L..6L).map { lunes.plusDays(it) }

    Column(Modifier.fillMaxWidth().padding(8.dp)) {
        CabeceraSemana(lunes, onSemanaAnterior, onSemanaSiguiente)
        // Nombres de los días.
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(ANCHO_HORAS))
            dias.forEach { dia ->
                val esHoy = dia == hoy
                val elegido = dia == diaSeleccionado
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSeleccionDia(dia) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        dia.dayOfWeek.getDisplayName(TextStyle.SHORT, ES_CO)
                            .take(3).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    esHoy -> MaterialTheme.colorScheme.primary
                                    elegido -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            dia.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                esHoy -> MaterialTheme.colorScheme.onPrimary
                                elegido -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().height(ALTO_HORA * horas.count())) {
            ColumnaHoras(horas)
            dias.forEach { dia ->
                ColumnaDia(
                    dia = dia,
                    horas = horas,
                    horario = horario,
                    bloques = bloques.filter { it.dia == dia },
                    bloqueado = dia in diasBloqueados,
                    onClick = { onSeleccionDia(dia) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        LeyendaSemana()
    }
}

@Composable
private fun CabeceraSemana(lunes: LocalDate, onAnterior: () -> Unit, onSiguiente: () -> Unit) {
    val domingo = lunes.plusDays(6)
    val mes = { d: LocalDate -> d.month.getDisplayName(TextStyle.SHORT, ES_CO).trimEnd('.') }
    val texto = if (lunes.month == domingo.month) {
        "${lunes.dayOfMonth} – ${domingo.dayOfMonth} de ${domingo.month.getDisplayName(TextStyle.FULL, ES_CO)}"
    } else {
        "${lunes.dayOfMonth} ${mes(lunes)} – ${domingo.dayOfMonth} ${mes(domingo)}"
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onAnterior) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Semana anterior")
        }
        Text(
            texto,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSiguiente) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Semana siguiente")
        }
    }
}

@Composable
private fun ColumnaHoras(horas: IntRange) {
    Column(Modifier.width(ANCHO_HORAS)) {
        horas.forEach { h ->
            Box(Modifier.height(ALTO_HORA).fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                Text(
                    when {
                        h == 0 || h == 12 -> if (h == 0) "12a" else "12p"
                        h < 12 -> "${h}a"
                        else -> "${h - 12}p"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ColumnaDia(
    dia: LocalDate,
    horas: IntRange,
    horario: HorarioSemanal,
    bloques: List<BloqueSemana>,
    bloqueado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val primeraHora = horas.first
    fun y(t: LocalTime): Dp = ALTO_HORA * ((t.hour - primeraHora) + t.minute / 60f)
    val lineas = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Box(
        modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 1.dp)
    ) {
        // Líneas de cada hora.
        horas.forEach { h ->
            Box(
                Modifier
                    .offset(y = ALTO_HORA * (h - primeraHora))
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(lineas)
            )
        }
        // Tu horario de trabajo de ese día, como fondo.
        if (!bloqueado) {
            horario.franjasDe(dia.dayOfWeek).forEach { franja ->
                Box(
                    Modifier
                        .offset(y = y(franja.inicio))
                        .fillMaxWidth()
                        .height(y(franja.fin) - y(franja.inicio))
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            }
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            )
        }
        bloques.forEach { b -> BloqueClase(b, y(b.inicio), ALTO_HORA * (b.minutos / 60f)) }
    }
}

@Composable
private fun BloqueClase(bloque: BloqueSemana, arriba: Dp, alto: Dp) {
    val moto = bloque.detalle.sesion.tipoClase == TipoVehiculo.MOTO
    val fondo = if (moto) MaterialTheme.coloresApp.motoContainer else MaterialTheme.coloresApp.carroContainer
    val texto = if (moto) MaterialTheme.coloresApp.onMotoContainer else MaterialTheme.coloresApp.onCarroContainer
    val acento = if (moto) MaterialTheme.coloresApp.moto else MaterialTheme.coloresApp.carro
    val forma = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .offset(y = arriba)
            .fillMaxWidth()
            .height(alto)
            .padding(vertical = 1.dp)
            .alpha(if (bloque.detalle.sesion.estado == EstadoSesion.TOMADA) 0.55f else 1f)
            .clip(forma)
            .background(fondo)
            .then(
                if (bloque.fueraDeHorario) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.error, forma)
                } else Modifier
            )
    ) {
        Box(Modifier.width(3.dp).fillMaxSize().background(acento))
        Text(
            bloque.detalle.alumno.nombre.substringBefore(' '),
            style = MaterialTheme.typography.labelSmall,
            color = texto,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 5.dp, top = 2.dp, end = 2.dp)
        )
    }
}

@Composable
private fun LeyendaSemana() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = ANCHO_HORAS),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PuntoLeyenda(MaterialTheme.coloresApp.carroContainer, "Carro")
        PuntoLeyenda(MaterialTheme.coloresApp.motoContainer, "Moto")
        PuntoLeyenda(MaterialTheme.colorScheme.surfaceContainerHigh, "Tu horario")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(3.dp))
            )
            Text(
                " Fuera de horario",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PuntoLeyenda(color: androidx.compose.ui.graphics.Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(
            " $texto",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
