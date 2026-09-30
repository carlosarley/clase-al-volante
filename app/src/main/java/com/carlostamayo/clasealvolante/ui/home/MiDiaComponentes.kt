package com.carlostamayo.clasealvolante.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ES_CO = Locale("es", "CO")
private val FORMATO_HORA = DateTimeFormatter.ofPattern("h:mm a", ES_CO)

internal fun hora(t: LocalDateTime): String = FORMATO_HORA.format(t)

/** "Martes 23 de septiembre". */
internal fun fechaLarga(d: LocalDate): String =
    d.dayOfWeek.getDisplayName(TextStyle.FULL, ES_CO).replaceFirstChar { it.uppercase() } +
        " ${d.dayOfMonth} de " + d.month.getDisplayName(TextStyle.FULL, ES_CO)

/** "hoy", "mañana" o "el jueves 25". */
internal fun cuandoEs(d: LocalDate, hoy: LocalDate): String = when (d) {
    hoy -> "hoy"
    hoy.plusDays(1) -> "mañana"
    else -> "el " + d.dayOfWeek.getDisplayName(TextStyle.FULL, ES_CO) + " ${d.dayOfMonth}"
}

@Composable
internal fun CabeceraDia(saludo: String, hoy: LocalDate) {
    Column(Modifier.padding(top = 4.dp, bottom = 4.dp)) {
        Text(
            saludo,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(fechaLarga(hoy), style = MaterialTheme.typography.headlineSmall)
    }
}

/** Colores de fondo y texto para lo que es de carro o de moto. */
@Composable
internal fun coloresTipo(tipo: TipoVehiculo): Pair<Color, Color> = when (tipo) {
    TipoVehiculo.CARRO -> MaterialTheme.coloresApp.carroContainer to MaterialTheme.coloresApp.onCarroContainer
    TipoVehiculo.MOTO -> MaterialTheme.coloresApp.motoContainer to MaterialTheme.coloresApp.onMotoContainer
}

/** Etiqueta chica "🚗 Carro · ABC123". */
@Composable
internal fun EtiquetaTipo(tipo: TipoVehiculo, placa: String? = null) {
    val (fondo, texto) = coloresTipo(tipo)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (tipo == TipoVehiculo.MOTO) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = texto
        )
        Spacer(Modifier.width(4.dp))
        Text(
            (if (tipo == TipoVehiculo.MOTO) "Moto" else "Carro") + (placa?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.labelMedium,
            color = texto
        )
    }
}

/**
 * La clase que importa ahora: la que está en curso o la siguiente. Trae todo
 * para salir a buscar al alumno sin abrir otra pantalla.
 */
@Composable
internal fun ClaseDestacadaCard(
    clase: ClaseDelDia?,
    siguienteOtroDia: ClaseDelDia?,
    ahora: LocalDateTime,
    hayClasesHoy: Boolean,
    onLlamar: (ClaseDelDia) -> Unit,
    onWhatsApp: (ClaseDelDia) -> Unit,
    onComoLlegar: (ClaseDelDia) -> Unit,
    onTomarEvidencia: (ClaseDelDia) -> Unit,
    onAgendar: () -> Unit
) {
    if (clase == null) {
        SinClasePorDelante(siguienteOtroDia, ahora.toLocalDate(), hayClasesHoy, onAgendar)
        return
    }
    val enCurso = clase.momento == MomentoClase.EN_CURSO
    val alumno = clase.detalle.alumno
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (enCurso) "EN CURSO" else "PRÓXIMA CLASE",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (enCurso) "termina ${textoRelativo(ahora, clase.fin)}"
                    else textoRelativo(ahora, clase.inicio),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${hora(clase.inicio)} – ${hora(clase.fin)}",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                alumno.nombre,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EtiquetaTipo(clase.tipo, clase.detalle.vehiculo?.placa)
                Text(
                    "${clase.detalle.sesion.numeroClases} clases",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            if (alumno.direccion.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        alumno.direccion,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (clase.clasesAsignadas > 0) {
                Spacer(Modifier.height(12.dp))
                val desde = clase.clasesTomadas + 1
                val hasta = (clase.clasesTomadas + clase.detalle.sesion.numeroClases)
                    .coerceAtMost(clase.clasesAsignadas)
                Text(
                    "Clases $desde–$hasta de ${clase.clasesAsignadas} de su paquete",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (clase.clasesTomadas.toFloat() / clase.clasesAsignadas).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    strokeCap = StrokeCap.Round,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    drawStopIndicator = {}
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(onClick = { onLlamar(clase) }) {
                    Icon(Icons.Rounded.Call, contentDescription = "Llamar")
                }
                FilledTonalIconButton(onClick = { onWhatsApp(clase) }) {
                    Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = "WhatsApp")
                }
                Button(
                    onClick = { onComoLlegar(clase) },
                    modifier = Modifier.weight(1f),
                    enabled = alumno.direccion.isNotBlank()
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cómo llegar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // La destacada siempre es de hoy, así que la evidencia ya se puede
            // tomar: al terminar la clase se cierra desde aquí mismo.
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { onTomarEvidencia(clase) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tomar evidencia", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SinClasePorDelante(
    siguiente: ClaseDelDia?,
    hoy: LocalDate,
    hayClasesHoy: Boolean,
    onAgendar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                if (hayClasesHoy) "Terminaste las clases de hoy" else "Hoy no tienes clases",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                siguiente?.let {
                    "La próxima es ${cuandoEs(it.inicio.toLocalDate(), hoy)} a las " +
                        "${hora(it.inicio)} con ${it.detalle.alumno.nombre}."
                } ?: "No tienes clases agendadas por delante.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (siguiente == null) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAgendar) { Text("Ir al calendario") }
            }
        }
    }
}

/** Un contador de pendientes: "3 · Reservas por aprobar". */
data class Pendiente(
    val titulo: String,
    val cantidad: Int,
    val icono: ImageVector,
    /** Color según lo que indica: por aprobar, nuevo, falta algo o solo informa. */
    val tono: TonoPendiente = TonoPendiente.POR_APROBAR,
    val onClick: () -> Unit
)

enum class TonoPendiente {
    /** Espera tu visto bueno (reservas): naranja. */
    POR_APROBAR,
    /** Algo nuevo que llegó (inscripciones): violeta. */
    NUEVO,
    /** Falta algo por hacer (evidencia): rojo suave. */
    FALTA,
    /** Solo informa (clases por delante): verde azulado. */
    INFORMA
}

/**
 * Pendientes en una grilla de a dos. Los que están en cero se apagan. Todas
 * las tarjetas miden lo mismo: el título reserva dos líneas aunque use una, y
 * en cada fila las dos se estiran a la más alta (por si la letra es grande).
 */
@Composable
internal fun GrillaPendientes(pendientes: List<Pendiente>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        pendientes.chunked(2).forEach { fila ->
            Row(
                Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                fila.forEach { p -> TarjetaPendiente(p, Modifier.weight(1f).fillMaxHeight()) }
                if (fila.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TarjetaPendiente(p: Pendiente, modifier: Modifier) {
    val esquema = MaterialTheme.colorScheme
    val (fondo, texto) = if (p.cantidad == 0) {
        esquema.surfaceContainerLow to esquema.onSurfaceVariant
    } else when (p.tono) {
        TonoPendiente.POR_APROBAR -> MaterialTheme.coloresApp.avisoContainer to
            MaterialTheme.coloresApp.onAvisoContainer
        TonoPendiente.NUEVO -> esquema.tertiaryContainer to esquema.onTertiaryContainer
        TonoPendiente.FALTA -> esquema.errorContainer to esquema.onErrorContainer
        TonoPendiente.INFORMA -> esquema.secondaryContainer to esquema.onSecondaryContainer
    }
    Card(
        onClick = p.onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = fondo, contentColor = texto)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(p.icono, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.weight(1f))
                Text(
                    p.cantidad.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(p.titulo, style = MaterialTheme.typography.labelLarge, minLines = 2, maxLines = 2)
        }
    }
}

/**
 * Una línea con el Pico y Placa de hoy y cuáles de tus vehículos caen. Sin
 * vehículos registrados se vuelve el recordatorio de agregarlos: toda la
 * franja lleva a Mis vehículos.
 */
@Composable
internal fun PicoYPlacaHoy(
    ciudad: String,
    digitos: Set<Int>?,
    festivo: String?,
    placasRestringidas: List<String>,
    sinVehiculos: Boolean = false,
    onAgregarVehiculo: () -> Unit = {}
) {
    val restringe = digitos != null && placasRestringidas.isNotEmpty()
    val (fondo, texto) = when {
        restringe -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        sinVehiculos -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow to MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onAgregarVehiculo,
        enabled = sinVehiculos,
        shape = MaterialTheme.shapes.medium,
        color = fondo,
        contentColor = texto
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Traffic, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        festivo != null -> "Festivo: $festivo"
                        digitos == null -> "Sin Pico y Placa hoy"
                        else -> "Pico y Placa: placas en " +
                            digitos.sortedBy { if (it == 0) 10 else it }.joinToString(", ")
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    when {
                        sinVehiculos -> "Agrega tu carro o moto para saber cada día si puede salir."
                        digitos == null -> ciudad.ifBlank { "Tu ciudad" }
                        placasRestringidas.isEmpty() -> "Todos tus vehículos pueden salir."
                        else -> "No puede salir: " + placasRestringidas.joinToString(", ")
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (sinVehiculos) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "Agregar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Las clases de hoy en orden, con una línea de tiempo a la izquierda: lo que
 * ya pasó en gris, lo que está en curso resaltado.
 */
@Composable
internal fun LineaDelDia(
    clases: List<ClaseDelDia>,
    onWhatsApp: (ClaseDelDia) -> Unit,
    onComoLlegar: (ClaseDelDia) -> Unit
) {
    Column {
        clases.forEachIndexed { i, clase ->
            FilaLinea(
                clase = clase,
                primera = i == 0,
                ultima = i == clases.lastIndex,
                onWhatsApp = onWhatsApp,
                onComoLlegar = onComoLlegar
            )
        }
    }
}

@Composable
private fun FilaLinea(
    clase: ClaseDelDia,
    primera: Boolean,
    ultima: Boolean,
    onWhatsApp: (ClaseDelDia) -> Unit,
    onComoLlegar: (ClaseDelDia) -> Unit
) {
    val pasada = clase.momento == MomentoClase.TERMINADA
    val enCurso = clase.momento == MomentoClase.EN_CURSO
    val linea = MaterialTheme.colorScheme.outlineVariant
    val atenuado = MaterialTheme.colorScheme.onSurfaceVariant

    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(78.dp).padding(top = 14.dp), horizontalAlignment = Alignment.End) {
            Text(
                hora(clase.inicio),
                style = MaterialTheme.typography.labelLarge,
                color = if (pasada) atenuado else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false
            )
            Text(
                hora(clase.fin),
                style = MaterialTheme.typography.labelSmall,
                color = atenuado,
                maxLines = 1,
                softWrap = false
            )
        }
        // Riel: línea vertical con un punto a la altura de la hora.
        Box(Modifier.width(28.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight()) {
                Box(Modifier.width(2.dp).height(18.dp).background(if (primera) Color.Transparent else linea))
                Box(
                    Modifier
                        .size(if (enCurso) 14.dp else 10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                enCurso -> MaterialTheme.colorScheme.primary
                                pasada -> linea
                                else -> MaterialTheme.colorScheme.surface
                            }
                        )
                        .border(
                            2.dp,
                            if (pasada) linea else MaterialTheme.colorScheme.primary,
                            CircleShape
                        )
                )
                Box(Modifier.width(2.dp).weight(1f).background(if (ultima) Color.Transparent else linea))
            }
        }
        Card(
            modifier = Modifier.weight(1f).padding(bottom = 10.dp).heightIn(min = 64.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (enCurso) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        clase.detalle.alumno.nombre,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (pasada) atenuado else Color.Unspecified,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EtiquetaTipo(clase.tipo)
                        when {
                            clase.sinEvidencia -> EtiquetaEstado(
                                "Sin evidencia",
                                MaterialTheme.coloresApp.avisoContainer,
                                MaterialTheme.coloresApp.onAvisoContainer
                            )
                            pasada -> EtiquetaEstado(
                                "Tomada",
                                MaterialTheme.coloresApp.exitoContainer,
                                MaterialTheme.coloresApp.onExitoContainer
                            )
                        }
                    }
                }
                if (!pasada) {
                    IconButton(onClick = { onWhatsApp(clase) }) {
                        Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = "WhatsApp")
                    }
                    IconButton(
                        onClick = { onComoLlegar(clase) },
                        enabled = clase.detalle.alumno.direccion.isNotBlank()
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = "Cómo llegar")
                    }
                }
            }
        }
    }
}

@Composable
internal fun EtiquetaEstado(texto: String, fondo: Color, color: Color) {
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/**
 * Acceso a una sección que no está en la barra de abajo. [insignia] > 0 pone
 * la burbuja con el número de pendientes sobre el ícono.
 */
data class Acceso(
    val titulo: String,
    val icono: ImageVector,
    val insignia: Int = 0,
    val onClick: () -> Unit
)

/** Accesos de a tres por fila: ícono en un círculo y el nombre debajo. */
@Composable
internal fun GrillaAccesos(accesos: List<Acceso>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        accesos.chunked(3).forEach { fila ->
            // Mismo alto en toda la fila, aunque algún nombre ocupe más.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fila.forEach { a ->
                    Card(
                        onClick = a.onClick,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BadgedBox(
                                badge = {
                                    if (a.insignia > 0) {
                                        Badge { Text(if (a.insignia > 99) "99+" else a.insignia.toString()) }
                                    }
                                }
                            ) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        a.icono,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            // En celulares angostos la letra se achica en vez de
                            // cortar "Cotizaciones" o "Inscripciones" con puntos.
                            BasicText(
                                a.titulo,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = LocalContentColor.current,
                                    textAlign = TextAlign.Center
                                ),
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 10.sp,
                                    maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                                    stepSize = 0.5.sp
                                )
                            )
                        }
                    }
                }
                repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
