package com.carlostamayo.clasealvolante.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.carlostamayo.clasealvolante.ClaseAlVolanteApp
import com.carlostamayo.clasealvolante.MainActivity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Una clase de hoy, ya lista para pintar. */
private data class ClaseHoy(
    val hora: String,
    val alumno: String,
    val tipo: TipoVehiculo,
    val placa: String?,
    val tomada: Boolean,
    val inicio: Long,
)

private data class DatosWidget(
    val clases: List<ClaseHoy>,
    /** Placas con Pico y Placa hoy (vacío = ninguna). */
    val conPicoYPlaca: List<String>,
    val hayVehiculos: Boolean,
)

// Paleta de la app (Color.kt): azul primario y superficies menta suaves, con modo oscuro apagado
private val Fondo = ColorProvider(day = Color(0xFFF4FBF8), night = Color(0xFF1A2321))
private val Fila = ColorProvider(day = Color(0xFFE3F4EE), night = Color(0xFF243230))
private val Destacada = ColorProvider(day = Color(0xFFD8E4FF), night = Color(0xFF233250))
private val Texto = ColorProvider(day = Color(0xFF1B2B27), night = Color(0xFFE2EEEA))
private val Suave = ColorProvider(day = Color(0xFF5B6F69), night = Color(0xFF9DB1AB))
private val Azul = ColorProvider(day = Color(0xFF1767E0), night = Color(0xFFADC6FF))
private val Rojo = ColorProvider(day = Color(0xFFC62828), night = Color(0xFFFF8A80))
private val Verde = ColorProvider(day = Color(0xFF006A60), night = Color(0xFF7FD8C8))

/**
 * Widget "Clases de hoy": la próxima clase, la lista del día y qué vehículo tiene Pico y Placa.
 * Lee directo de Room (no necesita internet). Se refresca cuando cambian las clases o los
 * vehículos (ClaseAlVolanteApp) y cada 30 min para el cambio de día.
 */
class ClasesHoyWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val datos = cargar(context)
        provideContent { Contenido(datos) }
    }

    private suspend fun cargar(context: Context): DatosWidget {
        val container = (context.applicationContext as? ClaseAlVolanteApp)?.container
            ?: return DatosWidget(emptyList(), emptyList(), false)
        val zona = ZoneId.systemDefault()
        val hoy = LocalDate.now(zona)
        val formatoHora = SimpleDateFormat("h:mm a", Locale("es", "CO"))

        val clases = container.sesionRepository.observarSesiones().first()
            .filter { d ->
                d.sesion.estado != EstadoSesion.CANCELADA &&
                    Instant.ofEpochMilli(d.sesion.fechaInicio).atZone(zona).toLocalDate() == hoy
            }
            .sortedBy { it.sesion.fechaInicio }
            .map { d ->
                ClaseHoy(
                    hora = formatoHora.format(Date(d.sesion.fechaInicio)),
                    alumno = d.alumno.nombre.trim().ifEmpty { "Alumno" },
                    tipo = d.sesion.tipoClase,
                    placa = d.vehiculo?.placa?.uppercase(),
                    tomada = d.sesion.estado == EstadoSesion.TOMADA,
                    inicio = d.sesion.fechaInicio,
                )
            }

        val vehiculos = container.vehiculoRepository.observarVehiculos().first()
        val ciudad = container.preferenciasPicoYPlaca.ciudad()
        val conPico = vehiculos.filter {
            PicoYPlacaValidator.validar(it.placa, hoy, ciudad, it.tipo) is ResultadoPicoYPlaca.ConRestriccion
        }.map { it.placa.uppercase() }

        return DatosWidget(clases, conPico, vehiculos.isNotEmpty())
    }
}

class ClasesHoyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ClasesHoyWidget()
}

private fun emoji(tipo: TipoVehiculo) = if (tipo == TipoVehiculo.MOTO) "🏍️" else "🚗"

@Composable
private fun Contenido(d: DatosWidget) {
    val ahora = System.currentTimeMillis()
    // Próxima = la primera que no se ha tomado y no terminó hace rato (45 min de margen)
    val proxima = d.clases.firstOrNull { !it.tomada && it.inicio + 45 * 60_000 > ahora }
    val pendientes = d.clases.count { !it.tomada }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Fondo)
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        // Cabecera
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Clases de hoy",
                style = TextStyle(color = Texto, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight(),
            )
            Box(
                modifier = GlanceModifier.background(Azul).cornerRadius(12.dp).padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "${d.clases.size}",
                    style = TextStyle(color = ColorProvider(day = Color.White, night = Color(0xFF001A45)), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
        Spacer(GlanceModifier.height(8.dp))

        // Próxima clase destacada
        when {
            d.clases.isEmpty() -> Mensaje("🌤️", "Hoy no tienes clases agendadas")
            proxima == null -> Mensaje("✅", "¡Terminaste las clases de hoy!")
            else -> Column(
                modifier = GlanceModifier.fillMaxWidth().background(Destacada).cornerRadius(16.dp).padding(10.dp),
            ) {
                Text("Próxima · ${proxima.hora}", style = TextStyle(color = Azul, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                Text(
                    "${emoji(proxima.tipo)} ${proxima.alumno}",
                    style = TextStyle(color = Texto, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                if (proxima.placa != null) {
                    Text(proxima.placa, style = TextStyle(color = Suave, fontSize = 12.sp))
                }
            }
        }

        // Resto del día
        val resto = d.clases.filter { it !== proxima }
        if (resto.isNotEmpty()) {
            Spacer(GlanceModifier.height(6.dp))
            LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                items(resto) { c ->
                    Column {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth().background(Fila).cornerRadius(14.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                c.hora,
                                style = TextStyle(color = Suave, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                modifier = GlanceModifier.width(62.dp),
                            )
                            Text(
                                "${if (c.tomada) "✓" else emoji(c.tipo)} ${c.alumno}",
                                style = TextStyle(
                                    color = if (c.tomada) Suave else Texto,
                                    fontSize = 13.sp,
                                    textDecoration = if (c.tomada) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                maxLines = 1,
                            )
                        }
                        Spacer(GlanceModifier.height(4.dp))
                    }
                }
            }
        } else {
            Spacer(GlanceModifier.defaultWeight())
        }

        // Pico y Placa de hoy
        if (d.hayVehiculos) {
            Spacer(GlanceModifier.height(4.dp))
            val texto = if (d.conPicoYPlaca.isEmpty()) "✅ Hoy ningún vehículo tiene pico y placa"
                else "🚫 Pico y placa: ${d.conPicoYPlaca.joinToString(", ")}"
            Text(
                texto,
                style = TextStyle(color = if (d.conPicoYPlaca.isEmpty()) Verde else Rojo, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
        if (pendientes > 1 && proxima != null) {
            Text("Te faltan $pendientes clases hoy", style = TextStyle(color = Suave, fontSize = 11.sp))
        }
    }
}

@Composable
private fun Mensaje(emoji: String, texto: String) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().background(Fila).cornerRadius(16.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, style = TextStyle(fontSize = 18.sp))
        Spacer(GlanceModifier.width(8.dp))
        Text(texto, style = TextStyle(color = Texto, fontSize = 13.sp, fontWeight = FontWeight.Bold))
    }
}
