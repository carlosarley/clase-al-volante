package com.carlostamayo.clasealvolante.ui.avisos

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.common.ListaCargando
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.data.notifications.MensajeAviso
import com.carlostamayo.clasealvolante.data.notifications.PreferenciasNotificacion
import com.carlostamayo.clasealvolante.data.notifications.ResumenDiarioReceiver
import com.carlostamayo.clasealvolante.data.preferencias.AvisosEnviados
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.util.AccionesContacto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Una clase de hoy con el mensaje ya redactado y si ya se avisó. */
data class AvisoDelDia(
    val sesionId: Long,
    val alumnoNombre: String,
    val alumnoTelefono: String,
    val horaTexto: String,
    val mensaje: String,
    val yaEnviado: Boolean
)

class AvisosDelDiaViewModel(
    sesionRepo: SesionRepository,
    private val preferencias: PreferenciasNotificacion,
    private val enviados: AvisosEnviados
) : ViewModel() {

    /**
     * Clases de hoy que siguen PROGRAMADAS y tienen teléfono, con el mensaje
     * armado. Se recombina con el registro de enviados para que marcar uno
     * refresque la lista al instante.
     */
    val avisos: Flow<List<AvisoDelDia>> =
        combine(sesionRepo.observarSesiones(), enviados.enviados) { sesiones, marcados ->
            val zona = ZoneId.systemDefault()
            val hoy = LocalDate.now(zona)
            sesiones
                .filter { detalle ->
                    val s = detalle.sesion
                    s.estado == EstadoSesion.PROGRAMADA &&
                        detalle.alumno.telefono.isNotBlank() &&
                        Instant.ofEpochMilli(s.fechaInicio).atZone(zona).toLocalDate() == hoy
                }
                .sortedBy { it.sesion.fechaInicio }
                .map { detalle -> aAviso(detalle, detalle.sesion.id in marcados) }
        }

    private fun aAviso(detalle: SesionConDetalle, yaEnviado: Boolean) = AvisoDelDia(
        sesionId = detalle.sesion.id,
        alumnoNombre = detalle.alumno.nombre,
        alumnoTelefono = detalle.alumno.telefono,
        horaTexto = FORMATO_HORA.format(Date(detalle.sesion.fechaInicio)),
        // Con el aviso apagado el chat se abre vacío: lo escribes tú.
        mensaje = if (!preferencias.avisoEstaActivo()) "" else MensajeAviso.construir(
            plantilla = preferencias.obtenerPlantillaAviso(),
            alumnoNombre = detalle.alumno.nombre,
            fechaInicioMillis = detalle.sesion.fechaInicio,
            minutosListoAntes = preferencias.obtenerMinutosListoAntes()
        ),
        yaEnviado = yaEnviado
    )

    fun marcarEnviado(sesionId: Long) = enviados.marcar(sesionId)
    fun desmarcar(sesionId: Long) = enviados.desmarcar(sesionId)

    companion object {
        private val FORMATO_HORA = SimpleDateFormat("h:mm a", Locale("es", "CO"))

        fun factory(
            sesionRepo: SesionRepository,
            preferencias: PreferenciasNotificacion,
            enviados: AvisosEnviados
        ) = viewModelFactory {
            initializer { AvisosDelDiaViewModel(sesionRepo, preferencias, enviados) }
        }
    }
}

/**
 * Pantalla para despachar de una sentada los avisos del día.
 *
 * El flujo está pensado para minimizar toques: le das a "Avisarles a todos" y
 * se abre WhatsApp con el primero; al volver del envío, la app ya tiene
 * preparado el siguiente y solo hay que tocar de nuevo. Android siempre
 * devuelve a la app anterior después de WhatsApp, así que no hay forma de
 * evitar ese regreso — pero sí de que caiga justo donde toca seguir.
 *
 * Un alumno se marca como avisado cuando se ABRE su WhatsApp, no cuando el
 * mensaje llega: la app no puede saber si le diste a enviar. Por eso cada
 * uno se puede desmarcar a mano.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvisosDelDiaScreen(
    sesionRepo: SesionRepository,
    preferencias: PreferenciasNotificacion,
    enviados: AvisosEnviados,
    onVolver: () -> Unit,
    onAvisarHorarioLibre: () -> Unit = {},
    onInvitarGrupos: () -> Unit = {}
) {
    val vm: AvisosDelDiaViewModel = viewModel(
        factory = AvisosDelDiaViewModel.factory(sesionRepo, preferencias, enviados)
    )
    // Null mientras Room responde: así se muestra "cargando" y no un
    // falso "no hay nada" durante el primer instante.
    val avisosCargados by vm.avisos.collectAsState(initial = null)
    val avisos = avisosCargados.orEmpty()
    val context = LocalContext.current

    val pendientes = avisos.filterNot { it.yaEnviado }

    // Sesión que se acaba de mandar a WhatsApp. Al volver a la pantalla se
    // marca como enviada: es la señal de que el usuario ya pasó por WhatsApp.
    var enVuelo by remember { mutableStateOf<Long?>(null) }
    val dueño = LocalLifecycleOwner.current
    DisposableEffect(dueño) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                enVuelo?.let {
                    vm.marcarEnviado(it)
                    enVuelo = null
                }
            }
        }
        dueño.lifecycle.addObserver(observador)
        onDispose { dueño.lifecycle.removeObserver(observador) }
    }

    // Cuando ya no queda nadie, se quita el resumen de la bandeja.
    DisposableEffect(pendientes.isEmpty()) {
        if (pendientes.isEmpty() && avisos.isNotEmpty()) {
            ResumenDiarioReceiver.ocultar(context)
        }
        onDispose { }
    }

    fun enviar(aviso: AvisoDelDia) {
        enVuelo = aviso.sesionId
        AccionesContacto.lanzarWhatsApp(
            context = context,
            telefono = aviso.alumnoTelefono,
            mensaje = aviso.mensaje
        )
    }

    PantallaConCabecera(
        titulo = "Avisos de hoy",
        tema = TemaCabecera.AVISOS,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver"
                )
            }
        }
    ) { padding ->
        if (avisosCargados == null) {
            ListaCargando(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp))
        } else if (avisos.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "No hay clases hoy con alumnos a quién avisarle.\n\n" +
                        "Aquí aparecen las clases programadas del día cuyo " +
                        "alumno tenga teléfono registrado.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(20.dp))
                BotonHorarioLibre(onAvisarHorarioLibre)
                BotonInvitarGrupos(onInvitarGrupos)
            }
            return@PantallaConCabecera
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            if (pendientes.isEmpty()) "Ya les avisaste a todos ✅"
                            else "Faltan ${pendientes.size} de ${avisos.size}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (pendientes.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Se abre WhatsApp con el mensaje escrito. Dale " +
                                    "enviar y vuelve: aquí te espera el siguiente.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { pendientes.firstOrNull()?.let { enviar(it) } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Send, contentDescription = null)
                                Text(
                                    "  Avisarle a " +
                                        pendientes.first().alumnoNombre
                                            .substringBefore(' ')
                                )
                            }
                        }
                    }
                }
            }

            item { BotonHorarioLibre(onAvisarHorarioLibre) }
            item { BotonInvitarGrupos(onInvitarGrupos) }

            items(avisos, key = { it.sesionId }) { aviso ->
                AvisoCard(
                    aviso = aviso,
                    onEnviar = { enviar(aviso) },
                    onDesmarcar = { vm.desmarcar(aviso.sesionId) }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/** Entrada a "Horario libre": avisar a los alumnos de carro o moto que se liberó un rato. */
@Composable
private fun BotonHorarioLibre(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)
    ) {
        Icon(Icons.Rounded.Campaign, contentDescription = null)
        Text("  Me quedó un horario libre")
    }
}

/** Invitación de una sola vez a los grupos de WhatsApp. */
@Composable
private fun BotonInvitarGrupos(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Groups, contentDescription = null)
        Text("  Invitar a mis grupos de WhatsApp")
    }
}

@Composable
private fun AvisoCard(
    aviso: AvisoDelDia,
    onEnviar: () -> Unit,
    onDesmarcar: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (aviso.yaEnviado)
                MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        aviso.alumnoNombre,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        aviso.horaTexto,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (aviso.yaEnviado) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Ya avisado",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                aviso.mensaje,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            if (aviso.yaEnviado) {
                TextButton(
                    onClick = onDesmarcar,
                    modifier = Modifier.padding(top = 4.dp)
                ) { Text("No alcancé a enviarlo") }
            } else {
                OutlinedButton(
                    onClick = onEnviar,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null)
                    Text("  Enviar por WhatsApp")
                }
            }
        }
    }
}
