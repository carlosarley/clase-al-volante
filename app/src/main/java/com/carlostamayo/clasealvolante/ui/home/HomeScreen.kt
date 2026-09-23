package com.carlostamayo.clasealvolante.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.data.repository.SolicitudAlumno
import com.carlostamayo.clasealvolante.data.repository.ReservaRepository
import com.carlostamayo.clasealvolante.data.repository.SolicitudRepository
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.AccionesContacto
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * Pantalla "Home": saludo, aviso de Pico y Placa hoy, lista de las clases del
 * día y accesos a las categorías principales (Calendario, Alumnos, Vehículos, Pagos).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    sesionRepo: SesionRepository,
    alumnoRepo: AlumnoRepository,
    vehiculoRepo: VehiculoRepository,
    onIrACalendario: () -> Unit,
    onIrAAlumnos: () -> Unit,
    onIrAVehiculos: () -> Unit,
    onIrAPagos: () -> Unit,
    onIrARegistros: () -> Unit,
    onIrACotizaciones: () -> Unit,
    onIrATeoria: () -> Unit,
    onIrASolicitudes: () -> Unit,
    onIrAReservas: () -> Unit,
    onIrAAvisos: () -> Unit,
    onIrACuenta: () -> Unit,
    solicitudRepo: SolicitudRepository,
    reservaRepo: ReservaRepository,
    prefsContacto: PreferenciasContacto,
    /** Ciudad del instructor: se le agrega a la dirección al abrir el mapa. */
    ciudad: String = ""
) {
    val contacto = rememberContactoLauncher(prefsContacto, ciudad)
    val sesiones by sesionRepo.observarSesiones().collectAsState(initial = emptyList())
    val vehiculos by vehiculoRepo.observarVehiculos().collectAsState(initial = emptyList())
    // Solo alumnos en proceso: los terminados no cuentan en el "👥 Alumnos: N"
    // del resumen ni participan en el conteo/filtro de clases del día.
    val alumnos by alumnoRepo.observarActivos().collectAsState(initial = emptyList())
    val solicitudes by solicitudRepo.observar().collectAsState(initial = emptyList())
    val reservas by reservaRepo.observar().collectAsState(initial = emptyList())

    val hoy = LocalDate.now()
    val zona = ZoneId.systemDefault()
    val sesionesHoy = remember(sesiones, hoy) {
        sesiones.filter {
            it.sesion.estado != EstadoSesion.CANCELADA &&
                Instant.ofEpochMilli(it.sesion.fechaInicio)
                    .atZone(zona).toLocalDate() == hoy
        }.sortedBy { it.sesion.fechaInicio }
    }
    // Conteo de clases TOMADA por (alumnoId, tipoClase). Sirve para mostrar
    // "X de Y" en cada tarjeta de clase del día sin tocar el repo.
    // Una sesión puede agrupar N clases (numeroClases = 2 => 90 min), por eso
    // sumamos numeroClases en vez de contar sesiones — así el Home coincide
    // con el conteo del detalle del alumno cuando cierras clases dobles.
    val tomadasPorAlumnoYTipo = remember(sesiones) {
        val acc = HashMap<Pair<Long, TipoVehiculo>, Int>()
        sesiones.forEach { detalle ->
            val s = detalle.sesion
            if (s.estado == EstadoSesion.TOMADA) {
                val key = s.alumnoId to s.tipoClase
                acc[key] = (acc[key] ?: 0) + s.numeroClases
            }
        }
        acc
    }

    val saludo = saludoSegunHora(LocalTime.now())
    val nombreFestivo = FestivosColombia.nombre(hoy)
    val infoPicoYPlaca = calcularInfoPicoYPlaca(hoy, nombreFestivo != null)
    // Pasamos cada vehículo por el validador real para respetar las reglas
    // por tipo (motos exentas en Bogotá, festivos, fines de semana, etc.).
    val placasRestringidas = remember(vehiculos, hoy) {
        vehiculos.filter { v ->
            com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
                .validar(v.placa, hoy, "Bogotá", v.tipo) is
                com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca.ConRestriccion
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Congelamos "ahora" cuando cambia la lista para que el texto "Hace X min"
    // no se reescriba en cada recomposición. Se refresca cuando llega una
    // solicitud nueva, que es la frecuencia útil.
    val ahoraMillis = remember(solicitudes) { System.currentTimeMillis() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Inicio") },
                actions = {
                    IconButton(onClick = onIrACuenta) {
                        Icon(Icons.Filled.AccountCircle, contentDescription = "Mi cuenta")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { TarjetaBienvenida(saludo, hoy) }

            if (solicitudes.isNotEmpty()) {
                items(solicitudes, key = { "solic-${it.id}" }) { s ->
                    SolicitudNotificacionCard(
                        solicitud = s,
                        ahoraMillis = ahoraMillis,
                        onAprobar = { scope.launch { solicitudRepo.aprobar(s) } },
                        onRechazar = { scope.launch { solicitudRepo.rechazar(s) } },
                        onClick = onIrASolicitudes
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        SyncWorker.encolar(context)
                        Toast.makeText(
                            context,
                            "Sincronización iniciada. Revisa Drive en 1-2 min.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null)
                    Text("  Sincronizar ahora")
                }
            }

            item {
                TarjetaResumenHoy(
                    nombreFestivo = nombreFestivo,
                    infoPicoYPlaca = infoPicoYPlaca,
                    placasRestringidas = placasRestringidas.map { it.placa },
                    totalAlumnos = alumnos.size,
                    clasesHoy = sesionesHoy.size
                )
            }

            item {
                Text(
                    "Clases de hoy",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (sesionesHoy.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No tienes clases programadas hoy.",
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(sesionesHoy, key = { it.sesion.id }) { detalle ->
                    val tipo = detalle.sesion.tipoClase
                    val tomadasEnApp = tomadasPorAlumnoYTipo[detalle.alumno.id to tipo] ?: 0
                    val previas = when (tipo) {
                        TipoVehiculo.CARRO -> detalle.alumno.clasesPreviasCarro
                        TipoVehiculo.MOTO -> detalle.alumno.clasesPreviasMoto
                    }
                    val asignadas = when (tipo) {
                        TipoVehiculo.CARRO -> detalle.alumno.clasesAsignadasCarro
                        TipoVehiculo.MOTO -> detalle.alumno.clasesAsignadasMoto
                    }
                    ClaseDeHoyCard(
                        detalle = detalle,
                        clasesTomadas = previas + tomadasEnApp,
                        clasesAsignadas = asignadas,
                        contacto = contacto
                    )
                }
            }

            item {
                Text(
                    "Categorías",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoriaCard(
                        titulo = "Calendario",
                        icono = Icons.Filled.CalendarMonth,
                        modifier = Modifier.weight(1f),
                        onClick = onIrACalendario
                    )
                    CategoriaCard(
                        titulo = "Alumnos",
                        icono = Icons.Filled.People,
                        modifier = Modifier.weight(1f),
                        onClick = onIrAAlumnos
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoriaCard(
                        titulo = "Vehículos",
                        icono = Icons.Filled.DirectionsCar,
                        modifier = Modifier.weight(1f),
                        onClick = onIrAVehiculos
                    )
                    CategoriaCard(
                        titulo = "Pagos",
                        icono = Icons.Filled.Payments,
                        modifier = Modifier.weight(1f),
                        onClick = onIrAPagos
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoriaCard(
                        titulo = "Avisos de hoy",
                        icono = Icons.Filled.Send,
                        modifier = Modifier.weight(1f),
                        onClick = onIrAAvisos
                    )
                    CategoriaCard(
                        titulo = "Registros",
                        icono = Icons.Filled.PhotoLibrary,
                        modifier = Modifier.weight(1f),
                        onClick = onIrARegistros
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoriaCard(
                        titulo = "Cotizaciones",
                        icono = Icons.Filled.PriceCheck,
                        modifier = Modifier.weight(1f),
                        onClick = onIrACotizaciones
                    )
                    CategoriaCard(
                        titulo = "Teoría",
                        icono = Icons.Filled.MenuBook,
                        modifier = Modifier.weight(1f),
                        onClick = onIrATeoria
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoriaCard(
                        // El contador entra en el título para no tocar el
                        // componente compartido solo por este caso.
                        titulo = if (reservas.isEmpty()) "Reservas"
                        else "Reservas (${reservas.size})",
                        icono = Icons.Filled.EventAvailable,
                        modifier = Modifier.weight(1f),
                        onClick = onIrAReservas
                    )
                    // Mantiene a Reservas con el mismo ancho que las demás
                    // tarjetas, que van de a dos por fila.
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

        }
    }

    ContactoDialogs(contacto)
}

@Composable
private fun TarjetaBienvenida(saludo: String, hoy: LocalDate) {
    val fmt = remember { SimpleDateFormat("EEEE dd 'de' MMMM yyyy", Locale("es", "CO")) }
    val fechaTexto = fmt.format(Date.from(hoy.atStartOfDay(ZoneId.systemDefault()).toInstant()))
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "  $saludo, instructor",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                fechaTexto.replaceFirstChar { it.uppercase() },
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun TarjetaResumenHoy(
    nombreFestivo: String?,
    infoPicoYPlaca: InfoPicoYPlaca,
    placasRestringidas: List<String>,
    totalAlumnos: Int,
    clasesHoy: Int
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Resumen de hoy", fontWeight = FontWeight.SemiBold)

            if (nombreFestivo != null) {
                Text(
                    "🎉 Hoy es festivo: $nombreFestivo",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text("Sin Pico y Placa hoy.")
            } else if (!infoPicoYPlaca.aplicaHoy) {
                Text(
                    "🚗 Fin de semana: sin Pico y Placa en Bogotá.",
                    modifier = Modifier.padding(top = 6.dp)
                )
            } else {
                val digitos = infoPicoYPlaca.digitosRestringidos
                    .sorted().joinToString(", ")
                Text(
                    "🚦 Pico y Placa hoy en Bogotá: restringe placas terminadas en $digitos.",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
                if (placasRestringidas.isNotEmpty()) {
                    Text(
                        "Tus vehículos restringidos: ${placasRestringidas.joinToString(", ")}",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text("Ninguno de tus vehículos tiene restricción hoy.")
                }
            }
            Text(
                "👥 Alumnos: $totalAlumnos · 📚 Clases hoy: $clasesHoy",
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClaseDeHoyCard(
    detalle: com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle,
    clasesTomadas: Int,
    clasesAsignadas: Int,
    contacto: ContactoLauncher
) {
    val fmt = remember { SimpleDateFormat("hh:mm a", Locale("es", "CO")) }
    val s = detalle.sesion
    val context = LocalContext.current
    val horaFin = remember(s.fechaInicio, s.numeroClases) {
        fmt.format(Date(s.fechaInicio + s.duracionMinutos * 60_000L))
    }
    val tipoEmoji = if (s.tipoClase == TipoVehiculo.MOTO) "🏍" else "🚗"
    val progreso = if (clasesAsignadas > 0) {
        "$tipoEmoji Clase $clasesTomadas de $clasesAsignadas"
    } else {
        "$tipoEmoji Clase ${clasesTomadas + 1} (sin paquete asignado)"
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Event, contentDescription = null)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        "${fmt.format(Date(s.fechaInicio))} – $horaFin · ${detalle.alumno.nombre}",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("${s.numeroClases} clase(s) · ${s.duracionMinutos} min")
                    Text(progreso)
                    detalle.vehiculo?.let { Text("Vehículo: ${it.placa}") }
                }
            }
            // Atajos rápidos para contactar al alumno sin salir del Home.
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledIconButton(
                    onClick = { AccionesContacto.llamar(context, detalle.alumno.telefono) }
                ) { Icon(Icons.Filled.Call, contentDescription = "Llamar") }
                FilledIconButton(
                    onClick = { contacto.whatsApp(detalle.alumno.telefono) }
                ) { Icon(Icons.Filled.Message, contentDescription = "WhatsApp") }
                FilledIconButton(
                    onClick = { contacto.mapas(detalle.alumno.direccion) }
                ) { Icon(Icons.Filled.Navigation, contentDescription = "Abrir en mapa") }
            }
        }
    }
}

@Composable
private fun CategoriaCard(
    titulo: String,
    icono: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = modifier.height(110.dp),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icono, contentDescription = null, modifier = Modifier.size(32.dp))
                Text(
                    titulo,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

/**
 * Notificación estilo "solicitud de amistad": avatar con la inicial, nombre
 * en negrita, "te envió una solicitud", tiempo relativo y botones inline
 * Aprobar/Eliminar. Tocar la tarjeta abre el detalle completo.
 */
@Composable
private fun SolicitudNotificacionCard(
    solicitud: SolicitudAlumno,
    ahoraMillis: Long,
    onAprobar: () -> Unit,
    onRechazar: () -> Unit,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarInicial(solicitud.nombre)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                            append(solicitud.nombre)
                        }
                        append(" te envió una solicitud")
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    tiempoRelativo(ahoraMillis - solicitud.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Button(
                        onClick = onAprobar,
                        modifier = Modifier.weight(1f)
                    ) { Text("Aprobar") }
                    OutlinedButton(
                        onClick = onRechazar,
                        modifier = Modifier.weight(1f)
                    ) { Text("Eliminar") }
                }
            }
        }
    }
}

@Composable
private fun AvatarInicial(nombre: String) {
    val inicial = nombre.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            inicial,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun tiempoRelativo(deltaMs: Long): String = when {
    deltaMs < 60_000 -> "Hace un momento"
    deltaMs < 3_600_000 -> "Hace ${deltaMs / 60_000} min"
    deltaMs < 86_400_000 -> "Hace ${deltaMs / 3_600_000} h"
    else -> "Hace ${deltaMs / 86_400_000} d"
}

private fun saludoSegunHora(hora: LocalTime): String = when (hora.hour) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

private data class InfoPicoYPlaca(
    val aplicaHoy: Boolean,
    val diaEsPar: Boolean,
    val digitosRestringidos: Set<Int>
)

private fun calcularInfoPicoYPlaca(hoy: LocalDate, esFestivo: Boolean): InfoPicoYPlaca {
    val esFinDeSemana = hoy.dayOfWeek == DayOfWeek.SATURDAY || hoy.dayOfWeek == DayOfWeek.SUNDAY
    val diaEsPar = hoy.dayOfMonth % 2 == 0
    val digitos = if (diaEsPar) setOf(1, 2, 3, 4, 5) else setOf(6, 7, 8, 9, 0)
    return InfoPicoYPlaca(
        aplicaHoy = !esFinDeSemana && !esFestivo,
        diaEsPar = diaEsPar,
        digitosRestringidos = digitos
    )
}
