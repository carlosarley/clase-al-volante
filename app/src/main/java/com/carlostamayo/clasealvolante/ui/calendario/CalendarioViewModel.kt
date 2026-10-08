package com.carlostamayo.clasealvolante.ui.calendario

import com.carlostamayo.clasealvolante.domain.agenda.FranjaHoraria
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Navigation
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.platform.LocalContext
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasDiasBloqueados
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.AccionesContacto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.SesionEntity
import com.carlostamayo.clasealvolante.data.local.entity.VehiculoEntity
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.DisponibilidadRepository
import com.carlostamayo.clasealvolante.data.repository.ResultadoChoque
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.data.repository.VehiculoRepository
import com.carlostamayo.clasealvolante.domain.festivos.FestivosColombia
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale

class CalendarioViewModel(
    private val sesionRepo: SesionRepository,
    alumnoRepo: AlumnoRepository,
    vehiculoRepo: VehiculoRepository,
    private val prefsDiasBloqueados: PreferenciasDiasBloqueados,
    private val disponibilidad: DisponibilidadRepository
) : ViewModel() {

    /** Días congelados: no se ofrecen en la página de reservas. */
    val diasBloqueados: StateFlow<Set<LocalDate>> = prefsDiasBloqueados.dias

    /** Rangos de horas congelados por fecha: no se ofrecen en la página de reservas. */
    val rangosCongelados: StateFlow<Map<LocalDate, List<FranjaHoraria>>> =
        prefsDiasBloqueados.rangos

    /** Congela de tal hora a tal hora en [fecha] y republica la web. */
    fun congelarRango(fecha: LocalDate, rango: FranjaHoraria) {
        prefsDiasBloqueados.agregarRango(fecha, rango)
        viewModelScope.launch { runCatching { disponibilidad.publicar() } }
    }

    /** Descongela ese rango de [fecha] y republica la web. */
    fun descongelarRango(fecha: LocalDate, rango: FranjaHoraria) {
        prefsDiasBloqueados.quitarRango(fecha, rango)
        viewModelScope.launch { runCatching { disponibilidad.publicar() } }
    }

    /** Mensaje para el snackbar (resultado de congelar / descongelar). */
    var aviso by mutableStateOf<String?>(null)
        private set

    fun avisoMostrado() { aviso = null }

    /**
     * Congela o descongela el día y republica la disponibilidad al instante: si
     * no se republica, el alumno sigue viendo los bloques viejos hasta el
     * próximo cambio en la agenda.
     */
    fun alternarBloqueo(fecha: LocalDate) {
        val congelado = prefsDiasBloqueados.alternar(fecha)
        aviso = if (congelado) {
            "Día congelado. Los alumnos ya no lo ven libre en la web."
        } else {
            "Día descongelado. Vuelve a aparecer en la web."
        }
        viewModelScope.launch { runCatching { disponibilidad.publicar() } }
    }

    val sesiones: Flow<List<SesionConDetalle>> = sesionRepo.observarSesiones()
    /** Todos los alumnos (incluye terminados). Útil para resolver la
     *  selección al editar una sesión existente. */
    val alumnos: Flow<List<AlumnoEntity>> = alumnoRepo.observarAlumnos()
    /** Solo alumnos activos: lo que se ofrece en el dropdown para agendar
     *  clases nuevas. Los terminados no aparecen. */
    val alumnosActivos: Flow<List<AlumnoEntity>> = alumnoRepo.observarActivos()
    val vehiculos: Flow<List<VehiculoEntity>> = vehiculoRepo.observarVehiculos()

    /** Duración de cada clase nueva (la que está en la configuración). */
    fun minutosPorClase(): Int = sesionRepo.minutosPorClase()

    suspend fun validarPicoYPlaca(vehiculoId: Long, fechaMillis: Long, ciudad: String) =
        sesionRepo.validarPicoYPlaca(vehiculoId, fechaMillis, ciudad)

    suspend fun validarChoqueHorario(
        fechaInicioMillis: Long,
        numeroClases: Int,
        excluirId: Long,
        minutosPorClase: Int
    ): ResultadoChoque = sesionRepo.validarChoqueHorario(
        fechaInicioMillis, numeroClases, excluirId, minutosPorClase
    )

    suspend fun advertenciasDeTopes(
        alumnoId: Long,
        fechaInicioMillis: Long,
        numeroClases: Int,
        excluirId: Long,
        tipo: TipoVehiculo,
        minutosPorClase: Int
    ): List<String> =
        sesionRepo.advertenciasDeTopes(
            alumnoId, fechaInicioMillis, numeroClases, excluirId, tipo, minutosPorClase
        )

    fun agendar(sesion: SesionEntity) {
        viewModelScope.launch { sesionRepo.agendar(sesion) }
    }

    fun actualizar(sesion: SesionEntity) {
        viewModelScope.launch { sesionRepo.actualizar(sesion) }
    }

    fun cancelar(sesionId: Long, motivo: String = "") {
        viewModelScope.launch { sesionRepo.cancelar(sesionId, motivo) }
    }

    fun eliminar(sesionId: Long) {
        viewModelScope.launch { sesionRepo.eliminar(sesionId) }
    }

    companion object {
        fun factory(
            s: SesionRepository,
            a: AlumnoRepository,
            v: VehiculoRepository,
            b: PreferenciasDiasBloqueados,
            d: DisponibilidadRepository
        ) = viewModelFactory { initializer { CalendarioViewModel(s, a, v, b, d) } }
    }
}
