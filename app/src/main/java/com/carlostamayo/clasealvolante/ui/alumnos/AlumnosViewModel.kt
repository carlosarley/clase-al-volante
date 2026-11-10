package com.carlostamayo.clasealvolante.ui.alumnos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.domain.etapas.CATEGORIAS_CARRO
import com.carlostamayo.clasealvolante.domain.etapas.CATEGORIAS_MOTO
import com.carlostamayo.clasealvolante.domain.etapas.calcularEstado
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.ui.common.DialogoFormulario
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import com.carlostamayo.clasealvolante.ui.common.SeccionFormulario
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.ContactoLauncher
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.DireccionColombia
import com.carlostamayo.clasealvolante.util.coincideBusqueda
import com.carlostamayo.clasealvolante.util.normalizarBusqueda
import com.carlostamayo.clasealvolante.util.AccionesContacto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Datos editables del alumno en el formulario. */
data class DatosAlumno(
    val nombre: String = "",
    val telefono: String = "",
    val direccion: String = "",
    val profesion: String = "",
    val cedula: String = "",
    val fechaExpedicion: String = "",
    val categoriaCarro: String = "",
    val categoriaMoto: String = "",
    val modalidad: ModalidadAlumno = ModalidadAlumno.NORMAL,
    val notas: String = "",
    val clasesPreviasCarro: Int = 0,
    val clasesPreviasMoto: Int = 0,
    val clasesAsignadasCarro: Int = 0,
    val clasesAsignadasMoto: Int = 0,
    val valorPaquete: Long = 0,
)

class AlumnosViewModel(private val repo: AlumnoRepository) : ViewModel() {
    val alumnos: Flow<List<AlumnoEntity>> = repo.observarActivos()
    val terminados: Flow<List<AlumnoEntity>> = repo.observarTerminados()

    /** Fotos de clases de alumnos que terminaron hace más de un mes. */
    val fotosTerminadosViejos = repo.fotosDeTerminadosViejos()

    /** Borra esas fotos del celular y avisa cuántas fueron por [onListo]. */
    fun liberarFotosTerminados(soloRespaldadas: Boolean, onListo: (Int) -> Unit) {
        viewModelScope.launch { onListo(repo.liberarFotosDeTerminados(soloRespaldadas)) }
    }
    fun clasesPorTipo(alumnoId: Long): Flow<com.carlostamayo.clasealvolante.data.repository.ConteoClases> =
        repo.clasesPorTipo(alumnoId)

    fun guardar(datos: DatosAlumno) {
        viewModelScope.launch {
            repo.guardar(
                AlumnoEntity(
                    nombre = datos.nombre, telefono = datos.telefono,
                    direccion = datos.direccion, profesion = datos.profesion,
                    cedula = datos.cedula, fechaExpedicion = datos.fechaExpedicion,
                    categoriaCarro = datos.categoriaCarro,
                    categoriaMoto = datos.categoriaMoto,
                    modalidad = datos.modalidad,
                    notas = datos.notas,
                    clasesPreviasCarro = datos.clasesPreviasCarro,
                    clasesPreviasMoto = datos.clasesPreviasMoto,
                    clasesAsignadasCarro = datos.clasesAsignadasCarro,
                    clasesAsignadasMoto = datos.clasesAsignadasMoto,
                    valorPaquete = datos.valorPaquete
                )
            )
        }
    }

    fun actualizar(actual: AlumnoEntity, datos: DatosAlumno) {
        viewModelScope.launch {
            repo.actualizar(
                actual.copy(
                    nombre = datos.nombre, telefono = datos.telefono,
                    direccion = datos.direccion, profesion = datos.profesion,
                    cedula = datos.cedula, fechaExpedicion = datos.fechaExpedicion,
                    categoriaCarro = datos.categoriaCarro,
                    categoriaMoto = datos.categoriaMoto,
                    modalidad = datos.modalidad,
                    notas = datos.notas,
                    clasesPreviasCarro = datos.clasesPreviasCarro,
                    clasesPreviasMoto = datos.clasesPreviasMoto,
                    clasesAsignadasCarro = datos.clasesAsignadasCarro,
                    clasesAsignadasMoto = datos.clasesAsignadasMoto,
                    valorPaquete = datos.valorPaquete
                )
            )
        }
    }

    fun marcarTerminado(alumno: AlumnoEntity, terminado: Boolean) {
        viewModelScope.launch { repo.marcarTerminado(alumno, terminado) }
    }

    fun eliminar(alumno: AlumnoEntity) {
        viewModelScope.launch { repo.eliminar(alumno) }
    }

    companion object {
        fun factory(repo: AlumnoRepository) = viewModelFactory {
            initializer { AlumnosViewModel(repo) }
        }
    }
}
