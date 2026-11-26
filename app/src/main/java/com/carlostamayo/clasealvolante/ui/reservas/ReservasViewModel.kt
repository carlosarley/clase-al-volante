package com.carlostamayo.clasealvolante.ui.reservas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.CancelacionPendiente
import com.carlostamayo.clasealvolante.data.repository.CancelacionRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoCancelacion
import com.carlostamayo.clasealvolante.data.repository.ReservaPendiente
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.carlostamayo.clasealvolante.data.repository.ReservaRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoAprobacion
import com.carlostamayo.clasealvolante.data.repository.agruparSeguidas
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.LinkAgenda
import kotlinx.coroutines.launch

/**
 * Reserva para la que hay que escoger a qué alumno corresponde. No es privada
 * porque el ViewModel la expone en una propiedad pública.
 */
data class EligiendoAlumno(
    val reserva: ReservaPendiente,
    val candidatos: List<AlumnoEntity>
)

/** Petición de cancelación con los datos ya resueltos para mostrarla. */
data class CancelacionConDetalle(
    val peticion: CancelacionPendiente,
    val alumnoNombre: String,
    val cuando: String,
    /** Inicio de la clase en epoch millis; null si ya no está en la agenda. */
    val inicioClase: Long?,
    /** Si pidió cambiarla: a qué día y hora ("Jue 9 de octubre, 10:30 a. m."). */
    val nuevaHora: String? = null
)

class ReservasViewModel(
    private val repo: ReservaRepository,
    private val cancelaciones: CancelacionRepository,
    private val accesos: AccesoAgendaRepository,
    private val alumnos: AlumnoRepository
) : ViewModel() {

    /**
     * Reservas de la clase más próxima a la más lejana. Las seguidas de un
     * mismo alumno (2 + 2 a continuación) salen como una sola de 4.
     */
    val reservas = repo.observar().map { lista ->
        agruparSeguidas(lista).sortedWith(compareBy({ it.fecha }, { it.inicio }))
    }

    /**
     * Peticiones de cancelación con el nombre del alumno y la fecha de la
     * clase ya resueltos: el documento de Firestore solo trae referencias.
     * Van de la clase más próxima a la más lejana; las que apuntan a una
     * clase que ya no existe, al final.
     */
    val cancelacionesPendientes: Flow<List<CancelacionConDetalle>> =
        cancelaciones.observar().map { lista ->
            lista.map { peticion ->
                val sesion = cancelaciones.sesionDe(peticion)
                CancelacionConDetalle(
                    peticion = peticion,
                    alumnoNombre = nombreParaTarjeta(peticion, sesion),
                    cuando = sesion?.let { textoDeSesion(it) }
                        ?: "Esa clase ya no está en tu agenda",
                    inicioClase = sesion?.fechaInicio,
                    nuevaHora = if (peticion.esCambio) {
                        val clases = peticion.nuevasClases ?: sesion?.numeroClases
                        FMT_CANCELACION.format(
                            peticion.nuevaFecha!!.atTime(peticion.nuevoInicio!!)
                        ).replaceFirstChar { it.uppercase() } +
                            (clases?.let { " · $it clases" } ?: "")
                    } else null
                )
            }.sortedWith(compareBy(nullsLast()) { it.inicioClase })
        }

    /**
     * Quién pide. Si la clase es de otro alumno distinto al del link, se
     * muestra el dueño real para que el instructor vea que no cuadra.
     */
    private suspend fun nombreParaTarjeta(
        peticion: CancelacionPendiente,
        sesion: SesionEntity?
    ): String {
        val deLink = cancelaciones.alumnoDe(peticion)?.nombre ?: "Un alumno"
        val dueno = sesion?.let { cancelaciones.duenoDeLaClase(it) } ?: return deLink
        return if (dueno.nombre == deLink) deLink
        else "$deLink (la clase es de ${dueno.nombre})"
    }

    private fun textoDeSesion(sesion: SesionEntity): String {
        val inicio = java.time.Instant.ofEpochMilli(sesion.fechaInicio)
            .atZone(java.time.ZoneId.systemDefault())
        return FMT_CANCELACION.format(inicio).replaceFirstChar { it.uppercase() } +
            " · ${sesion.numeroClases} clases"
    }

    /**
     * Cancela la clase y deja escrito en WhatsApp el aviso al alumno de que
     * quedó cancelada (si ese mensaje no está apagado).
     */
    fun aceptarCancelacion(
        peticion: CancelacionPendiente,
        contacto: ContactoLauncher,
        mensajes: com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes
    ) {
        viewModelScope.launch {
            aviso = when (val r = cancelaciones.aceptar(peticion)) {
                is ResultadoCancelacion.Cancelada -> {
                    r.alumno?.let { alumno ->
                        mensajes.cancelacion(alumno.nombre, r.sesion)?.let {
                            contacto.whatsApp(alumno.telefono, it)
                        }
                    }
                    "Clase cancelada. El cupo quedó libre."
                }
                is ResultadoCancelacion.Reprogramada -> {
                    r.alumno?.let { alumno ->
                        // Se reusa el recordatorio (respeta si está apagado):
                        // ya dice el día y la hora nuevos.
                        val recordatorio = mensajes.recordatorio(alumno.nombre, r.nueva)
                        if (recordatorio.isNotBlank()) {
                            contacto.whatsApp(
                                alumno.telefono,
                                "✅ Listo, tu clase quedó cambiada.\n\n$recordatorio"
                            )
                        }
                    }
                    if (r.nueva.fechaInicio == r.anterior.fechaInicio) {
                        "Listo: la clase quedó de ${r.nueva.numeroClases} clases."
                    } else "Clase cambiada a la hora nueva."
                }
                ResultadoCancelacion.ClaseNoEncontrada ->
                    "Esa clase ya no existía en tu agenda."
                ResultadoCancelacion.NoEsDelAlumno ->
                    "Esa petición apuntaba a la clase de otro alumno. La descarté."
                ResultadoCancelacion.HorarioOcupado ->
                    "Ya tienes otra clase a esa hora. Déjala igual y coordina " +
                        "otro horario con el alumno."
                ResultadoCancelacion.SinVehiculoDisponible ->
                    "Ese día no tienes vehículo libre de Pico y Placa para esa clase."
            }
        }
    }

    fun rechazarCancelacion(peticion: CancelacionPendiente) {
        viewModelScope.launch {
            cancelaciones.rechazar(peticion)
            aviso = if (peticion.esCambio) "Petición descartada. La clase queda a la misma hora."
            else "Petición descartada. La clase sigue en pie."
        }
    }

    /** Alumnos activos entre los que se escoge a quién mandarle el link. */
    val alumnosActivos = alumnos.observarActivos()

    /** Mensaje para el snackbar (resultado de aprobar/rechazar). */
    var aviso by mutableStateOf<String?>(null)
        private set

    /** No null mientras se le pregunta al instructor de quién es la reserva. */
    var eligiendo by mutableStateOf<EligiendoAlumno?>(null)
        private set

    /**
     * Agenda la reserva y deja escrito en WhatsApp el aviso al alumno de que
     * su clase quedó programada (reusa el recordatorio, que ya dice el día y
     * la hora; si está apagado no se abre el chat).
     */
    fun aprobar(
        reserva: ReservaPendiente,
        contacto: ContactoLauncher,
        mensajes: com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes,
        alumnoId: Long? = null
    ) {
        viewModelScope.launch {
            when (val r = repo.aprobar(reserva, alumnoId)) {
                is ResultadoAprobacion.Aprobada -> {
                    eligiendo = null
                    r.sesion?.let { sesion ->
                        val recordatorio = mensajes.recordatorio(r.alumno.nombre, sesion)
                        if (recordatorio.isNotBlank()) {
                            contacto.whatsApp(
                                r.alumno.telefono,
                                "✅ Listo, tu clase quedó programada.\n\n$recordatorio"
                            )
                        }
                    }
                    aviso = if (r.totalClases > reserva.numeroClases) {
                        "Se juntó con la clase que ya tenía: quedó una de " +
                            "${r.totalClases} clases para ${r.alumno.nombre}."
                    } else {
                        "Clase agendada para ${r.alumno.nombre}."
                    }
                }
                is ResultadoAprobacion.RequiereElegirAlumno -> {
                    eligiendo = if (r.candidatos.isEmpty()) {
                        aviso = "Ese teléfono no está registrado. Inscribe " +
                            "primero al alumno y vuelve a aprobar."
                        null
                    } else {
                        EligiendoAlumno(reserva, r.candidatos)
                    }
                }
                ResultadoAprobacion.HorarioOcupado -> {
                    eligiendo = null
                    aviso = "Ya tienes otra clase a esa hora. Rechaza la " +
                        "reserva y coordina otro horario."
                }
                ResultadoAprobacion.SinVehiculoDisponible -> {
                    eligiendo = null
                    aviso = "Ese día no tienes vehículo libre de Pico y Placa " +
                        "para esa clase."
                }
                is ResultadoAprobacion.Error -> {
                    eligiendo = null
                    aviso = r.mensaje
                }
            }
        }
    }

    fun rechazar(reserva: ReservaPendiente) {
        viewModelScope.launch {
            repo.rechazar(reserva)
            aviso = "Reserva rechazada."
        }
    }

    fun cerrarSelector() { eligiendo = null }

    fun avisoMostrado() { aviso = null }

    /**
     * Arma el link personal del alumno y lo manda por el [contacto] de la
     * pantalla, que abre WhatsApp o WhatsApp Business según la preferencia
     * guardada (o pregunta). Si no se pudo generar (sin sesión o sin red)
     * avisa en vez de mandar un link roto.
     */
    fun enviarLink(
        contacto: ContactoLauncher,
        mensajes: com.carlostamayo.clasealvolante.data.preferencias.PreferenciasMensajes,
        alumno: AlumnoEntity
    ) {
        viewModelScope.launch {
            val url = accesos.linkPara(alumno)
            if (url == null) {
                aviso = LinkAgenda.MENSAJE_FALLO
                return@launch
            }
            contacto.whatsApp(
                telefono = alumno.telefono,
                mensaje = mensajes.linkAgenda(url, alumno)
            )
        }
    }

    companion object {
        private val FMT_CANCELACION: java.time.format.DateTimeFormatter =
            java.time.format.DateTimeFormatter.ofPattern(
                "EEE d 'de' MMMM, h:mm a", java.util.Locale("es", "CO")
            )

        fun factory(
            repo: ReservaRepository,
            cancelaciones: CancelacionRepository,
            accesos: AccesoAgendaRepository,
            alumnos: AlumnoRepository
        ) = viewModelFactory {
            initializer { ReservasViewModel(repo, cancelaciones, accesos, alumnos) }
        }
    }
}
