package com.carlostamayo.clasealvolante.ui.alumnos

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.EstadoSesion
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.local.relation.SesionConDetalle
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.SesionRepository
import com.carlostamayo.clasealvolante.domain.etapas.EtapaAlumno
import com.carlostamayo.clasealvolante.domain.etapas.calcularEstado
import com.carlostamayo.clasealvolante.domain.etapas.fechasDeEtapas
import com.carlostamayo.clasealvolante.domain.etapas.serializarFechasEtapas
import com.carlostamayo.clasealvolante.ui.contacto.ContactoDialogs
import com.carlostamayo.clasealvolante.ui.contacto.rememberContactoLauncher
import com.carlostamayo.clasealvolante.util.LinkAgenda
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlumnoDetalleViewModel(
    private val alumnoRepo: AlumnoRepository,
    sesionRepo: SesionRepository,
    pagoRepo: com.carlostamayo.clasealvolante.data.repository.PagoRepository,
    claseTeoriaRepo: com.carlostamayo.clasealvolante.data.repository.ClaseTeoriaRepository,
    alumnoId: Long
) : ViewModel() {
    val alumno = alumnoRepo.observarAlumno(alumnoId)
    val sesiones = sesionRepo.observarSesionesDeAlumno(alumnoId)
    val conteo = alumnoRepo.clasesPorTipo(alumnoId)
    val totalPagado = pagoRepo.totalPorAlumno(alumnoId)
    val clasesTeoria = claseTeoriaRepo.observarPorAlumno(alumnoId)

    fun marcarTerminado(alumno: AlumnoEntity, terminado: Boolean) {
        viewModelScope.launch { alumnoRepo.marcarTerminado(alumno, terminado) }
    }

    /**
     * Marca/desmarca una etapa del checklist actualizando el bitmask y la
     * fecha: cada vez que se pulsa para marcar se guarda el momento actual;
     * al desmarcar se borra la fecha de esa etapa.
     */
    fun cambiarEtapa(alumno: AlumnoEntity, etapa: EtapaAlumno, completada: Boolean) {
        viewModelScope.launch {
            val fechas = fechasDeEtapas(alumno.etapasFechas).toMutableMap()
            if (completada) fechas[etapa.orden] = System.currentTimeMillis()
            else fechas.remove(etapa.orden)
            alumnoRepo.actualizar(
                alumno.copy(
                    etapas = etapa.aplicar(alumno.etapas, completada),
                    etapasFechas = serializarFechasEtapas(fechas)
                )
            )
        }
    }

    companion object {
        fun factory(
            a: AlumnoRepository,
            s: SesionRepository,
            p: com.carlostamayo.clasealvolante.data.repository.PagoRepository,
            c: com.carlostamayo.clasealvolante.data.repository.ClaseTeoriaRepository,
            alumnoId: Long
        ) = viewModelFactory {
            initializer { AlumnoDetalleViewModel(a, s, p, c, alumnoId) }
        }
    }
}
