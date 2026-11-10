package com.carlostamayo.clasealvolante.ui.home

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PriceCheck
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.carlostamayo.clasealvolante.ui.common.FondoCabecera
import androidx.compose.runtime.Composable
import com.carlostamayo.clasealvolante.ui.theme.LocalModoTema
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.billing.LicenciaVitalicia
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import java.io.File
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.CancelacionRepository
import com.carlostamayo.clasealvolante.data.repository.ReservaRepository
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.data.repository.SolicitudAlumno
import com.carlostamayo.clasealvolante.data.repository.SolicitudRepository
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import com.carlostamayo.clasealvolante.data.sync.SyncWorker
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import com.carlostamayo.clasealvolante.domain.picoyplaca.PicoYPlacaValidator
import com.carlostamayo.clasealvolante.domain.picoyplaca.ResultadoPicoYPlaca
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import com.carlostamayo.clasealvolante.util.AccionesContacto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Inicio: "mi día". Arriba la clase que importa ahora (en curso o la
 * siguiente) con los botones para salir a buscar al alumno; debajo lo que
 * está pendiente, el Pico y Placa de hoy, la línea del día y accesos a las
 * secciones que no están en la barra de abajo.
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
    /** Abre la cámara para la evidencia de esa sesión. */
    onTomarEvidencia: (Long) -> Unit,
    solicitudRepo: SolicitudRepository,
    reservaRepo: ReservaRepository,
    /** Cancelaciones y cambios de hora: se atienden en Reservas, junto a ellas. */
    cancelacionRepo: CancelacionRepository,
    prefsContacto: PreferenciasContacto,
    /** Ciudad del instructor: Pico y Placa y la dirección al abrir el mapa. */
    ciudad: String = "",
    /** Nombre del instructor (el de su cuenta de Google) para el saludo. */
    nombre: String? = null,
    /** Avatar o foto elegidos en Cuenta; sin elegir, el saludo lleva al zorro. */
    fotoPerfil: FotoPerfil = FotoPerfil(),
    archivoFoto: File? = null,
    /** Si toca mostrar (una vez) el aviso de agregar vehículo. */
    mostrarAvisoVehiculo: Boolean = false,
    onAvisoVehiculoCerrado: () -> Unit = {}
) {
    val contacto = rememberContactoLauncher(prefsContacto, ciudad)
    val sesiones by sesionRepo.observarSesiones().collectAsState(initial = emptyList())
    // Null mientras Room responde, para no confundir "cargando" con "no hay".
    val vehiculosCargados by vehiculoRepo.observarVehiculos().collectAsState(initial = null)
    val vehiculos = vehiculosCargados.orEmpty()
    val solicitudes by solicitudRepo.observar().collectAsState(initial = emptyList())
    val reservas by reservaRepo.observar().collectAsState(initial = emptyList())
    val cancelaciones by cancelacionRepo.observar().collectAsState(initial = emptyList())
    val porRevisarEnReservas = reservas.size + cancelaciones.size
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // "Ahora" avanza solo cada minuto: suficiente para que la clase en curso
    // pase a terminada sin recomponer en cada frame.
    var ahora by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            ahora = LocalDateTime.now()
        }
    }
    val dia = remember(sesiones, ahora) { armarMiDia(sesiones, ahora) }
    val hoy = ahora.toLocalDate()

    val festivo = FestivosColombia.nombre(hoy)
    val digitos = PicoYPlacaValidator.digitosRestringidos(hoy, ciudad)
    val placasRestringidas = remember(vehiculos, hoy, ciudad) {
        vehiculos.filter {
            PicoYPlacaValidator.validar(it.placa, hoy, ciudad, it.tipo) is
                ResultadoPicoYPlaca.ConRestriccion
        }.map { it.placa }
    }

    // Fondo con siluetas detrás de la barra, igual en todas las pestañas.
    PantallaConCabecera(
        titulo = "Inicio",
        tema = TemaCabecera.INICIO,
        actions = {
            IconButton(
                onClick = {
                    SyncWorker.encolar(context)
                    Toast.makeText(
                        context,
                        "Sincronización iniciada. Revisa Drive en 1-2 min.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.SINCRONIZAR)
            ) {
                Icon(Icons.Rounded.CloudSync, contentDescription = "Sincronizar ahora")
            }
            BotonModoTema()
        }
    ) { padding ->
        InicioContenido(
            dia = dia,
            ahora = ahora,
            saludo = saludoSegunHora(ahora.toLocalTime()),
            nombre = nombre,
            fotoPerfil = fotoPerfil,
            archivoFoto = archivoFoto,
            exclusivosPermitidos = LicenciaVitalicia.tiene(),
            ciudad = ciudad,
            digitosPicoYPlaca = digitos,
            festivo = festivo,
            placasRestringidas = placasRestringidas,
            solicitudes = solicitudes,
            pendientes = listOf(
                Pendiente("Reservas y cancelaciones", porRevisarEnReservas, Icons.Rounded.EventAvailable, onClick = onIrAReservas),
                Pendiente("Inscripciones nuevas", solicitudes.size, Icons.Rounded.PersonAdd, tono = TonoPendiente.NUEVO, onClick = onIrASolicitudes),
                Pendiente("Clases sin evidencia", dia.evidenciasPendientes, Icons.Rounded.CameraAlt, tono = TonoPendiente.FALTA, onClick = onIrACalendario),
                Pendiente("Por delante hoy", dia.pendientesHoy, Icons.Rounded.Today, tono = TonoPendiente.INFORMA, onClick = onIrAAvisos)
            ),
            accesos = listOf(
                Acceso("Reservas", Icons.Rounded.EventAvailable, insignia = porRevisarEnReservas, onClick = onIrAReservas),
                Acceso("Avisos", Icons.AutoMirrored.Rounded.Send, onClick = onIrAAvisos),
                Acceso("Registros", Icons.Rounded.PhotoLibrary, onClick = onIrARegistros),
                Acceso("Cotizaciones", Icons.Rounded.PriceCheck, onClick = onIrACotizaciones),
                Acceso("Teoría", Icons.AutoMirrored.Rounded.MenuBook, onClick = onIrATeoria),
                Acceso("Inscripciones", Icons.Rounded.PersonAdd, insignia = solicitudes.size, onClick = onIrASolicitudes)
            ),
            onAprobarSolicitud = { s -> scope.launch { solicitudRepo.aprobar(s) } },
            onRechazarSolicitud = { s -> scope.launch { solicitudRepo.rechazar(s) } },
            onVerSolicitudes = onIrASolicitudes,
            onLlamar = { AccionesContacto.llamar(context, it.detalle.alumno.telefono) },
            onWhatsApp = { contacto.whatsApp(it.detalle.alumno.telefono) },
            onComoLlegar = { contacto.mapas(it.detalle.alumno.direccion) },
            onTomarEvidencia = { onTomarEvidencia(it.detalle.sesion.id) },
            onIrACalendario = onIrACalendario,
            sinVehiculos = vehiculosCargados?.isEmpty() == true,
            totalVehiculos = vehiculos.size,
            onAgregarVehiculo = onIrAVehiculos,
            contentPadding = padding
        )
    }

    // Aviso de una sola vez: sin vehículo no se puede revisar el Pico y Placa.
    // Espera a que Room responda para no saltar mientras carga.
    if (mostrarAvisoVehiculo && vehiculosCargados?.isEmpty() == true) {
        AvisoAgregarVehiculo(
            onAgregar = {
                onAvisoVehiculoCerrado()
                onIrAVehiculos()
            },
            onAhoraNo = onAvisoVehiculoCerrado
        )
    }

    ContactoDialogs(contacto)
}

/** El inicio ya armado, sin repositorios: lo usa la pantalla y las capturas. */
@Composable
internal fun InicioContenido(
    dia: EstadoMiDia,
    ahora: LocalDateTime,
    saludo: String,
    ciudad: String,
    digitosPicoYPlaca: Set<Int>?,
    festivo: String?,
    placasRestringidas: List<String>,
    solicitudes: List<SolicitudAlumno>,
    pendientes: List<Pendiente>,
    accesos: List<Acceso>,
    onAprobarSolicitud: (SolicitudAlumno) -> Unit,
    onRechazarSolicitud: (SolicitudAlumno) -> Unit,
    onVerSolicitudes: () -> Unit,
    onLlamar: (ClaseDelDia) -> Unit,
    onWhatsApp: (ClaseDelDia) -> Unit,
    onComoLlegar: (ClaseDelDia) -> Unit,
    onIrACalendario: () -> Unit,
    onTomarEvidencia: (ClaseDelDia) -> Unit = {},
    /** Sin vehículos registrados: el saludo invita a agregarlos. */
    sinVehiculos: Boolean = false,
    totalVehiculos: Int = 1,
    onAgregarVehiculo: () -> Unit = {},
    /** Nombre del instructor para el saludo; sin nombre, solo "Buenos días". */
    nombre: String? = null,
    fotoPerfil: FotoPerfil = FotoPerfil(),
    archivoFoto: File? = null,
    /** Si puede mostrar los avatares personales (cuenta del desarrollador). */
    exclusivosPermitidos: Boolean = false,
    contentPadding: PaddingValues = PaddingValues()
) {
    val ahoraMillis = remember(solicitudes) { System.currentTimeMillis() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 4.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SaludoDelDia(
                saludo = saludo,
                nombre = nombre,
                hoy = dia.hoy,
                mensaje = mensajePicoYPlaca(
                    digitosPicoYPlaca, festivo, placasRestringidas, sinVehiculos, totalVehiculos, ciudad
                ),
                onAgregarVehiculo = onAgregarVehiculo,
                modifier = Modifier.objetivoRecorrido(ObjetivoRecorrido.PICO_Y_PLACA),
                foto = fotoPerfil,
                archivoFoto = archivoFoto,
                exclusivosPermitidos = exclusivosPermitidos
            )
        }
        item {
            Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.CLASE_DESTACADA)) {
            ClaseDestacadaCard(
                clase = dia.destacada,
                siguienteOtroDia = dia.siguienteOtroDia,
                ahora = ahora,
                hayClasesHoy = dia.clases.isNotEmpty(),
                onLlamar = onLlamar,
                onWhatsApp = onWhatsApp,
                onComoLlegar = onComoLlegar,
                onTomarEvidencia = onTomarEvidencia,
                onAgendar = onIrACalendario
            )
            }
        }
        items(solicitudes, key = { "solic-${it.id}" }) { s ->
            SolicitudNotificacionCard(
                solicitud = s,
                ahoraMillis = ahoraMillis,
                onAprobar = { onAprobarSolicitud(s) },
                onRechazar = { onRechazarSolicitud(s) },
                onClick = onVerSolicitudes
            )
        }
        item {
            Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.PENDIENTES)) {
                GrillaPendientes(pendientes)
            }
        }
        if (dia.clases.isNotEmpty()) {
            item { TituloSeccion("Tu día", "${dia.clases.size} clases") }
            item { LineaDelDia(dia.clases, onWhatsApp, onComoLlegar) }
        }
        item { TituloSeccion("Más") }
        item { GrillaAccesos(accesos) }
    }
}

@Composable
private fun TituloSeccion(titulo: String, detalle: String? = null) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
        Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        detalle?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                    Button(onClick = onAprobar, modifier = Modifier.weight(1f)) {
                        Text("Aprobar")
                    }
                    OutlinedButton(onClick = onRechazar, modifier = Modifier.weight(1f)) {
                        Text("Eliminar")
                    }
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
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

private fun tiempoRelativo(deltaMs: Long): String = when {
    deltaMs < 60_000 -> "Hace un momento"
    deltaMs < 3_600_000 -> "Hace ${deltaMs / 60_000} min"
    deltaMs < 86_400_000 -> "Hace ${deltaMs / 3_600_000} h"
    else -> "Hace ${deltaMs / 86_400_000} d"
}

internal fun saludoSegunHora(hora: LocalTime): String = when (hora.hour) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

/**
 * Cambia entre modo claro y oscuro, al lado de sincronizar. Muestra el modo
 * al que se pasa: la luna en claro, el sol en oscuro.
 */
@Composable
internal fun BotonModoTema() {
    val modo = LocalModoTema.current ?: return
    IconButton(onClick = modo.alternar) {
        Icon(
            if (modo.oscuro) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = if (modo.oscuro) "Pasar a modo claro" else "Pasar a modo oscuro"
        )
    }
}
