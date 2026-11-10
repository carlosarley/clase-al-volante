package com.carlostamayo.clasealvolante.ui.avisos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.domain.avisos.AvisoHuecoLibre
import com.carlostamayo.clasealvolante.domain.avisos.DiaHueco
import com.carlostamayo.clasealvolante.domain.avisos.EnlacesGrupos
import com.carlostamayo.clasealvolante.domain.avisos.GruposAlumnos
import com.carlostamayo.clasealvolante.domain.avisos.HuecoLibre
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.SelectorCapsula
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.ui.horario.hora12
import kotlinx.coroutines.flow.Flow
import java.time.LocalTime

/**
 * "Me quedó un horario libre": el instructor dice de qué vehículo, qué día y
 * de qué hora a qué hora. Si tiene grupo de avisos de ese vehículo, lo manda
 * en un solo envío; si no (o además), se lo pasa a cada alumno por WhatsApp,
 * uno tras otro.
 */
@Composable
fun HuecoLibreScreen(
    /** Alumnos activos (Room); aquí se filtran los de carro o moto. */
    alumnosActivos: Flow<List<AlumnoEntity>>,
    prefsContacto: PreferenciasContacto,
    enlaces: EnlacesGrupos,
    onVolver: () -> Unit,
    /** Solo para capturas: arranca con el horario ya elegido. */
    huecoInicial: HuecoLibre? = null
) {
    val alumnosCargados by alumnosActivos.collectAsState(initial = null)
    val contacto = rememberContactoLauncher(prefsContacto)
    val envio = rememberEnvioUnoAUno()

    var tipo by rememberSaveable { mutableStateOf(huecoInicial?.tipo ?: TipoVehiculo.CARRO) }
    var dia by rememberSaveable { mutableStateOf(huecoInicial?.dia ?: DiaHueco.HOY) }
    var inicio by rememberSaveable { mutableStateOf(huecoInicial?.inicio) }
    var fin by rememberSaveable { mutableStateOf(huecoInicial?.fin) }
    var texto by rememberSaveable { mutableStateOf("") }
    var pidiendoHoras by remember { mutableStateOf(false) }

    val desde = inicio
    val hasta = fin
    val hueco = if (desde != null && hasta != null) HuecoLibre(tipo, dia, desde, hasta) else null
    // Cada cambio de vehículo, día u horas reescribe el texto: lo editado a
    // mano antes ya no cuadraría con el nuevo horario.
    LaunchedEffect(hueco) {
        texto = hueco?.let { AvisoHuecoLibre.textoBase(it, ::hora12) }.orEmpty()
    }
    val listo = hueco != null && texto.isNotBlank()
    val enlaceGrupo = enlaces.avisosDe(tipo)

    val destinatarios = alumnosCargados?.let { AvisoHuecoLibre.destinatarios(it, tipo) }
    val pendientes = envio.pendientes(destinatarios.orEmpty())

    fun enviar(alumno: AlumnoEntity) {
        envio.abriendo(alumno.id)
        contacto.whatsApp(alumno.telefono, AvisoHuecoLibre.paraAlumno(texto, alumno.nombre))
    }

    ContactoDialogs(contacto)
    if (pidiendoHoras) {
        RangoHorasDialog(
            inicial = desde,
            onConfirmar = { i, f -> inicio = i; fin = f; pidiendoHoras = false },
            onCancelar = { pidiendoHoras = false }
        )
    }

    PantallaConCabecera(
        titulo = "Horario libre",
        tema = TemaCabecera.AVISOS,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
            }
        }
    ) { padding ->
        if (destinatarios == null) {
            ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
            return@PantallaConCabecera
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SelectorCapsula(
                        opciones = TipoVehiculo.entries.reversed(),
                        elegida = tipo,
                        onElegir = { tipo = it },
                        texto = { if (it == TipoVehiculo.MOTO) "Moto" else "Carro" },
                        icono = { if (it == TipoVehiculo.MOTO) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar }
                    )
                    SelectorCapsula(
                        opciones = DiaHueco.entries,
                        elegida = dia,
                        onElegir = { dia = it },
                        texto = { it.texto }
                    )
                    OutlinedButton(
                        onClick = { pidiendoHoras = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(26.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null)
                        Text(
                            if (desde != null && hasta != null) "  De ${hora12(desde)} a ${hora12(hasta)}"
                            else "  ¿De qué hora a qué hora?"
                        )
                    }
                    if (hueco != null) {
                        OutlinedTextField(
                            value = texto,
                            onValueChange = { texto = it },
                            label = { Text("Mensaje") },
                            supportingText = {
                                Text("${AvisoHuecoLibre.COMODIN_ALUMNO} se cambia por el nombre de cada alumno.")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            minLines = 3
                        )
                    }
                    TarjetaGrupo(
                        tipo = tipo,
                        hayGrupo = enlaceGrupo.isNotBlank(),
                        listo = listo,
                        onEnviar = { contacto.compartirEnGrupo(GruposAlumnos.paraGrupo(texto)) }
                    )
                    ResumenEnvio(
                        total = destinatarios.size,
                        pendientes = pendientes,
                        tipo = tipo,
                        listo = listo,
                        principal = enlaceGrupo.isBlank(),
                        onEnviar = { pendientes.firstOrNull()?.let(::enviar) }
                    )
                }
            }
            items(destinatarios, key = { it.id }) { alumno ->
                DestinatarioCard(
                    alumno = alumno,
                    yaEnviado = alumno.id in envio.enviados,
                    habilitado = listo,
                    onEnviar = { enviar(alumno) },
                    onDesmarcar = { envio.desmarcar(alumno.id) }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/** Un solo envío al grupo de avisos; sin grupo, explica dónde se configura. */
@Composable
private fun TarjetaGrupo(tipo: TipoVehiculo, hayGrupo: Boolean, listo: Boolean, onEnviar: () -> Unit) {
    val vehiculo = if (tipo == TipoVehiculo.MOTO) "moto" else "carro"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (hayGrupo) "A todos de una vez" else "¿Sin enviar uno por uno?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (hayGrupo) "Se abre WhatsApp con el mensaje: elige tu grupo de avisos de $vehiculo y envía."
                else "Crea un grupo de avisos de $vehiculo y pega su enlace en Cuenta → Mensajes → " +
                    "Grupos de WhatsApp. Ahí te explicamos cómo.",
                style = MaterialTheme.typography.bodySmall
            )
            if (!hayGrupo) return@Column
            Spacer(Modifier.height(12.dp))
            Button(onClick = onEnviar, enabled = listo, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Campaign, contentDescription = null)
                Text("  Enviar al grupo de $vehiculo")
            }
        }
    }
}

@Composable
private fun ResumenEnvio(
    total: Int,
    pendientes: List<AlumnoEntity>,
    tipo: TipoVehiculo,
    listo: Boolean,
    principal: Boolean,
    onEnviar: () -> Unit
) {
    val vehiculo = if (tipo == TipoVehiculo.MOTO) "moto" else "carro"
    Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(
            when {
                total == 0 -> "No tienes alumnos activos de $vehiculo con celular"
                pendientes.isEmpty() -> "Ya les avisaste a todos ✅"
                pendientes.size == total -> "Uno por uno: $total ${if (total == 1) "alumno" else "alumnos"} de $vehiculo"
                else -> "Uno por uno: faltan ${pendientes.size} de $total"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (pendientes.isEmpty()) return@Column
        Text(
            if (listo) "Le llega con su nombre. Dale enviar y vuelve: aquí te espera el siguiente."
            else "Elige el horario para armar el mensaje.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        val nombre = pendientes.first().nombre.trim().substringBefore(' ')
        if (principal) {
            Button(onClick = onEnviar, enabled = listo, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                Text("  Avisarle a $nombre")
            }
        } else {
            OutlinedButton(onClick = onEnviar, enabled = listo, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                Text("  Avisarle a $nombre")
            }
        }
    }
}

/** Desde y hasta en dos pasos con el mismo reloj, como las franjas del horario. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangoHorasDialog(
    inicial: LocalTime?,
    onConfirmar: (LocalTime, LocalTime) -> Unit,
    onCancelar: () -> Unit
) {
    var desde by remember { mutableStateOf<LocalTime?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val estado = rememberTimePickerState(
        initialHour = inicial?.hour ?: 8,
        initialMinute = inicial?.minute ?: 0,
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (desde == null) "¿Desde qué hora?" else "¿Hasta qué hora?") },
        text = {
            Column {
                desde?.let {
                    Text(
                        "Desde las ${hora12(it)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                }
                TimePicker(state = estado)
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val elegida = LocalTime.of(estado.hour, estado.minute)
                val primera = desde
                when {
                    primera == null -> { desde = elegida; error = null }
                    !elegida.isAfter(primera) -> error = "La hora final debe ser después de las ${hora12(primera)}."
                    else -> onConfirmar(primera, elegida)
                }
            }) { Text(if (desde == null) "Siguiente" else "Listo") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}
