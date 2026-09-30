package com.carlostamayo.clasealvolante.ui.teoria

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ClaseTeoriaEntity
import com.carlostamayo.clasealvolante.data.local.entity.FaseTeoria
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.repository.AlumnoRepository
import com.carlostamayo.clasealvolante.data.repository.ClaseTeoriaRepository
import com.carlostamayo.clasealvolante.domain.etapas.ConfigTeoria
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlumnoTeoriaViewModel(
    private val alumnoRepo: AlumnoRepository,
    private val claseRepo: ClaseTeoriaRepository,
    alumnoId: Long
) : ViewModel() {
    val alumno = alumnoRepo.observarAlumno(alumnoId)
    val clases = claseRepo.observarPorAlumno(alumnoId)

    fun guardar(
        alumnoId: Long,
        tipo: TipoVehiculo,
        fase: FaseTeoria,
        numeroClase: Int,
        numeroModulo: String,
        existente: ClaseTeoriaEntity?
    ) {
        viewModelScope.launch {
            claseRepo.guardarSlot(
                alumnoId = alumnoId,
                tipo = tipo,
                fase = fase,
                numeroClase = numeroClase,
                numeroModulo = numeroModulo,
                existente = existente
            )
        }
    }

    fun eliminar(clase: ClaseTeoriaEntity) {
        viewModelScope.launch { claseRepo.eliminar(clase) }
    }

    companion object {
        fun factory(
            a: AlumnoRepository,
            c: ClaseTeoriaRepository,
            alumnoId: Long
        ) = viewModelFactory {
            initializer { AlumnoTeoriaViewModel(a, c, alumnoId) }
        }
    }
}

/** Identifica un slot abierto en el diálogo de edición. */
private data class SlotEditando(
    val tipo: TipoVehiculo,
    val fase: FaseTeoria,
    val numeroClase: Int,
    val existente: ClaseTeoriaEntity?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlumnoTeoriaScreen(
    alumnoId: Long,
    alumnoRepo: AlumnoRepository,
    claseRepo: ClaseTeoriaRepository,
    onVolver: () -> Unit
) {
    val vm: AlumnoTeoriaViewModel = viewModel(
        factory = AlumnoTeoriaViewModel.factory(alumnoRepo, claseRepo, alumnoId)
    )
    val alumno by vm.alumno.collectAsState(initial = null)
    val clases by vm.clases.collectAsState(initial = emptyList())

    var slotEditando by remember { mutableStateOf<SlotEditando?>(null) }

    PantallaConCabecera(
        titulo = "Teoría · ${alumno?.nombre ?: ""}",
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
        val actual = alumno
        if (actual == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Cargando…")
            }
            return@PantallaConCabecera
        }

        val esRecat = actual.modalidad == ModalidadAlumno.RECATEGORIZACION
        val secciones = remember(actual) {
            buildList<Triple<TipoVehiculo, String, ConfigTeoria.Plan>> {
                if (esRecat) {
                    // En recategorización el plan es único (5 teóricas, 0 taller)
                    // sin importar la categoría destino. Mostramos UNA sola
                    // sección; usamos el tipo derivado de la categoría que
                    // tenga el alumno (carro tiene prioridad si tiene ambas).
                    val tipoVisible = when {
                        actual.categoriaCarro.isNotBlank() -> TipoVehiculo.CARRO
                        actual.categoriaMoto.isNotBlank() -> TipoVehiculo.MOTO
                        else -> TipoVehiculo.CARRO
                    }
                    val etiqueta = listOf(actual.categoriaCarro, actual.categoriaMoto)
                        .firstOrNull { it.isNotBlank() } ?: "Recategorización"
                    add(Triple(tipoVisible, etiqueta, ConfigTeoria.PLAN_RECATEGORIZACION))
                } else {
                    val planCarro = ConfigTeoria.para(actual.categoriaCarro)
                    if (planCarro != null) add(Triple(TipoVehiculo.CARRO, actual.categoriaCarro, planCarro))
                    val planMoto = ConfigTeoria.para(actual.categoriaMoto)
                    if (planMoto != null) add(Triple(TipoVehiculo.MOTO, actual.categoriaMoto, planMoto))
                }
            }
        }

        if (secciones.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Este alumno aún no tiene categoría definida. " +
                        "Edítalo en Alumnos para asignarle A2, B1, C1, C2 o C3.",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            return@PantallaConCabecera
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            secciones.forEach { (tipo, categoria, plan) ->
                val clasesTipo = clases.filter { it.tipo == tipo }
                val teoriaHechas = clasesTipo.count { it.fase == FaseTeoria.TEORIA }
                val tallerHechas = clasesTipo.count { it.fase == FaseTeoria.TALLER }
                val progreso = ConfigTeoria.Progreso(teoriaHechas, tallerHechas, plan)

                item {
                    EncabezadoSeccion(
                        tipo = tipo,
                        categoria = categoria,
                        progreso = progreso,
                        esRecategorizacion = esRecat
                    )
                }
                item {
                    GrupoClases(
                        titulo = "Clases de teoría",
                        icono = Icons.Rounded.MenuBook,
                        fase = FaseTeoria.TEORIA,
                        total = plan.teoria,
                        clasesExistentes = clasesTipo.filter { it.fase == FaseTeoria.TEORIA },
                        onAbrirSlot = { num, existente ->
                            slotEditando = SlotEditando(tipo, FaseTeoria.TEORIA, num, existente)
                        }
                    )
                }
                if (plan.taller > 0) {
                    item {
                        GrupoClases(
                            titulo = "Clases de taller",
                            icono = Icons.Rounded.Build,
                            fase = FaseTeoria.TALLER,
                            total = plan.taller,
                            clasesExistentes = clasesTipo.filter { it.fase == FaseTeoria.TALLER },
                            onAbrirSlot = { num, existente ->
                                slotEditando = SlotEditando(tipo, FaseTeoria.TALLER, num, existente)
                            }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    slotEditando?.let { slot ->
        DialogModulo(
            slot = slot,
            onGuardar = { modulo ->
                vm.guardar(
                    alumnoId = alumnoId,
                    tipo = slot.tipo,
                    fase = slot.fase,
                    numeroClase = slot.numeroClase,
                    numeroModulo = modulo,
                    existente = slot.existente
                )
                slotEditando = null
            },
            onEliminar = {
                slot.existente?.let { vm.eliminar(it) }
                slotEditando = null
            },
            onCancelar = { slotEditando = null }
        )
    }
}

@Composable
private fun EncabezadoSeccion(
    tipo: TipoVehiculo,
    categoria: String,
    progreso: ConfigTeoria.Progreso,
    esRecategorizacion: Boolean = false
) {
    val color = when {
        esRecategorizacion -> Color(0xFF8E24AA)
        tipo == TipoVehiculo.MOTO -> Color(0xFFFB8C00)
        else -> Color(0xFF1E88E5)
    }
    val icono = if (tipo == TipoVehiculo.MOTO) Icons.Rounded.TwoWheeler else Icons.Rounded.DirectionsCar
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icono, contentDescription = null, tint = color)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (esRecategorizacion) "Recategorización ($categoria)"
                    else "Categoría $categoria",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = color
                )
            }
            Text(
                if (progreso.plan.taller > 0)
                    "Plan: ${progreso.plan.teoria} clases de teoría + ${progreso.plan.taller} de taller"
                else
                    "Plan: ${progreso.plan.teoria} clases de teoría",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
            LinearProgressIndicator(
                progress = { progreso.fraccion },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = color,
                trackColor = color.copy(alpha = 0.18f)
            )
            Text(
                "${progreso.hechas}/${progreso.total} clases registradas" +
                    if (progreso.completo) "  ·  ✅ completo" else "",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun GrupoClases(
    titulo: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    fase: FaseTeoria,
    total: Int,
    clasesExistentes: List<ClaseTeoriaEntity>,
    onAbrirSlot: (numeroClase: Int, existente: ClaseTeoriaEntity?) -> Unit
) {
    val porNumero = remember(clasesExistentes) {
        clasesExistentes.associateBy { it.numeroClase }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icono, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(titulo, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            // Renderizamos cada slot del 1..total. Existentes muestran el módulo
            // y la fecha; los vacíos muestran "Sin módulo" y un botón "+".
            (1..total).forEach { num ->
                val existente = porNumero[num]
                SlotFila(
                    numero = num,
                    fase = fase,
                    existente = existente,
                    onClick = { onAbrirSlot(num, existente) }
                )
            }
        }
    }
}

@Composable
private fun SlotFila(
    numero: Int,
    fase: FaseTeoria,
    existente: ClaseTeoriaEntity?,
    onClick: () -> Unit
) {
    val baseColor = if (fase == FaseTeoria.TEORIA) Color(0xFFE53935) else Color(0xFFFB8C00)
    val completo = existente != null
    val bg = if (completo) baseColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(baseColor.copy(alpha = if (completo) 1f else 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "$numero",
                color = if (completo) Color.White else baseColor,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (existente != null) {
                Text(
                    "Módulo ${existente.numeroModulo}",
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    formatoFecha(existente.fecha),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Sin módulo",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (completo) {
            Icon(
                Icons.Rounded.Edit,
                contentDescription = "Editar módulo",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Icon(
                Icons.Rounded.Check,
                contentDescription = "Registrar módulo",
                tint = baseColor
            )
        }
    }
}

@Composable
private fun DialogModulo(
    slot: SlotEditando,
    onGuardar: (String) -> Unit,
    onEliminar: () -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember(slot) {
        mutableStateOf(slot.existente?.numeroModulo ?: "")
    }
    val valido = texto.isNotBlank()
    val faseTxt = if (slot.fase == FaseTeoria.TEORIA) "teoría" else "taller"

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Clase ${slot.numeroClase} de $faseTxt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("¿Qué módulo se vio en esta clase? Puede ser un número o texto.")
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it.take(60) },
                    label = { Text("Módulo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onGuardar(texto.trim()) }, enabled = valido) {
                Text("Guardar")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (slot.existente != null) {
                    OutlinedButton(onClick = onEliminar) { Text("Borrar") }
                }
                TextButton(onClick = onCancelar) { Text("Cancelar") }
            }
        }
    )
}

private val fmtFechaSlot = SimpleDateFormat("dd MMM yyyy", Locale("es", "CO"))

private fun formatoFecha(millis: Long): String =
    fmtFechaSlot.format(Date(millis))
