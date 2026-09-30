package com.carlostamayo.clasealvolante.ui.teoria

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.domain.etapas.EtapaAlumno
import com.carlostamayo.clasealvolante.domain.etapas.calcularEstado
import kotlinx.coroutines.launch

/**
 * Pantalla Teoría: muestra los alumnos activos que aún no han aprobado la
 * etapa de Teoría y permite marcarles esa etapa como completada para que
 * avancen al Taller. Está pensada como vista de "cohorte" para revisar a
 * todos los que están en la primera etapa del proceso al tiempo.
 */
class TeoriaViewModel(private val repo: AlumnoRepository) : ViewModel() {
    val alumnos = repo.observarActivos()

    fun completarTeoria(alumno: AlumnoEntity) {
        viewModelScope.launch {
            repo.actualizar(
                alumno.copy(etapas = EtapaAlumno.TEORIA.aplicar(alumno.etapas, true))
            )
        }
    }

    companion object {
        fun factory(repo: AlumnoRepository) = viewModelFactory {
            initializer { TeoriaViewModel(repo) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeoriaScreen(
    repo: AlumnoRepository,
    onVerAlumno: (Long) -> Unit,
    onVolver: () -> Unit
) {
    val vm: TeoriaViewModel = viewModel(factory = TeoriaViewModel.factory(repo))
    val alumnos by vm.alumnos.collectAsState(initial = emptyList())

    // Los alumnos de refuerzo no llevan checklist, así que no aparecen en Teoría.
    val normales = remember(alumnos) {
        alumnos.filter { it.modalidad != ModalidadAlumno.REFUERZO }
    }
    val enTeoria = remember(normales) {
        normales.filter { !EtapaAlumno.TEORIA.completadaEn(it.etapas) }
            .sortedBy { it.nombre }
    }
    val terminaronTeoria = remember(normales) {
        normales.filter { EtapaAlumno.TEORIA.completadaEn(it.etapas) }
            .sortedBy { it.nombre }
    }

    PantallaConCabecera(
        titulo = "Teoría",
        tema = TemaCabecera.TEORIA,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver"
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ResumenTeoria(enTeoria.size, terminaronTeoria.size) }

            item {
                Text(
                    "Pendientes de teoría",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (enTeoria.isEmpty()) {
                item {
                    EmptyState(
                        icono = Icons.Rounded.CheckCircle,
                        titulo = "Nadie pendiente de teoría",
                        descripcion = "Todos tus alumnos ya pasaron la teoría. ¡Buen trabajo!"
                    )
                }
            } else {
                items(enTeoria, key = { it.id }) { alumno ->
                    AlumnoTeoriaCard(
                        alumno = alumno,
                        onAbrir = { onVerAlumno(alumno.id) },
                        onCompletar = { vm.completarTeoria(alumno) }
                    )
                }
            }

            if (terminaronTeoria.isNotEmpty()) {
                item {
                    Text(
                        "Ya pasaron teoría",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(terminaronTeoria, key = { "ok-${it.id}" }) { alumno ->
                    AlumnoTeoriaCard(
                        alumno = alumno,
                        onAbrir = { onVerAlumno(alumno.id) },
                        onCompletar = null
                    )
                }
            }
        }
    }
}

@Composable
private fun ResumenTeoria(pendientes: Int, aprobaron: Int) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.MenuBook,
                contentDescription = null,
                tint = EtapaAlumno.TEORIA.color
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text("Etapa 1 · Teoría", fontWeight = FontWeight.SemiBold)
                Text(
                    "$pendientes pendientes · $aprobaron aprobaron",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AlumnoTeoriaCard(
    alumno: AlumnoEntity,
    onAbrir: () -> Unit,
    onCompletar: (() -> Unit)?
) {
    val estado = remember(alumno.etapas) { calcularEstado(alumno.etapas) }
    // Icono según las categorías que tenga: si solo moto → moto, si solo carro →
    // carro, si tiene ambas o ninguna → libro (icono neutral de teoría).
    val icono = when {
        alumno.categoriaCarro.isNotBlank() && alumno.categoriaMoto.isBlank() ->
            Icons.Rounded.DirectionsCar
        alumno.categoriaMoto.isNotBlank() && alumno.categoriaCarro.isBlank() ->
            Icons.Rounded.TwoWheeler
        else -> Icons.Rounded.MenuBook
    }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onAbrir)) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(estado.color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icono, contentDescription = null, tint = estado.color)
                }
                Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(alumno.nombre, fontWeight = FontWeight.SemiBold)
                    val cats = buildList {
                        if (alumno.categoriaCarro.isNotBlank()) add("🚗 ${alumno.categoriaCarro}")
                        if (alumno.categoriaMoto.isNotBlank()) add("🏍 ${alumno.categoriaMoto}")
                    }
                    val sub = buildList {
                        if (cats.isNotEmpty()) add(cats.joinToString("  "))
                        if (alumno.telefono.isNotBlank()) add(alumno.telefono)
                    }.joinToString(" · ")
                    if (sub.isNotEmpty()) {
                        Text(sub, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (onCompletar != null) {
                    FilledTonalButton(onClick = onCompletar) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Aprobó")
                    }
                } else {
                    AssistChip(
                        onClick = {},
                        label = { Text("✓ Aprobó") },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.coloresApp.exitoContainer,
                            labelColor = MaterialTheme.coloresApp.onExitoContainer
                        )
                    )
                }
            }
            LinearProgressIndicator(
                progress = { estado.fraccion },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = estado.color,
                trackColor = estado.color.copy(alpha = 0.18f)
            )
            Text(
                "Etapa ${estado.completadas}/6 · ${estado.etiqueta}",
                style = MaterialTheme.typography.labelSmall,
                color = estado.color,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
