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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlumnoDetalleScreen(
    alumnoId: Long,
    alumnoRepo: AlumnoRepository,
    sesionRepo: SesionRepository,
    pagoRepo: com.carlostamayo.clasealvolante.data.repository.PagoRepository,
    claseTeoriaRepo: com.carlostamayo.clasealvolante.data.repository.ClaseTeoriaRepository,
    accesoAgendaRepo:
        com.carlostamayo.clasealvolante.data.repository.AccesoAgendaRepository,
    prefsContacto: PreferenciasContacto,
    onVolver: () -> Unit
) {
    val vm: AlumnoDetalleViewModel = viewModel(
        factory = AlumnoDetalleViewModel.factory(
            alumnoRepo, sesionRepo, pagoRepo, claseTeoriaRepo, alumnoId
        )
    )

    val alumno by vm.alumno.collectAsState(initial = null)
    val sesiones by vm.sesiones.collectAsState(initial = emptyList())
    val conteo by vm.conteo.collectAsState(
        initial = com.carlostamayo.clasealvolante.data.repository.ConteoClases(0, 0)
    )
    val totalPagado by vm.totalPagado.collectAsState(initial = 0L)
    val clasesTeoria by vm.clasesTeoria.collectAsState(initial = emptyList())
    val contexto = androidx.compose.ui.platform.LocalContext.current
    // Abre WhatsApp o WhatsApp Business según la preferencia guardada; si no
    // hay, muestra el selector con "recordar mi decisión".
    val contacto = rememberContactoLauncher(prefsContacto)
    ContactoDialogs(contacto)
    // Generar y publicar el link de agenda toca red, así que va en una corrutina.
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    var confirmarRevocar by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }

    // Revocar invalida un link que el alumno YA tiene en su WhatsApp, así que
    // se confirma antes.
    if (confirmarRevocar) {
        alumno?.let { actual ->
            AlertDialog(
                onDismissRequest = { confirmarRevocar = false },
                title = { Text("¿Revocar el link de ${actual.nombre}?") },
                text = {
                    Text(
                        "El enlace que tiene dejará de funcionar de inmediato y " +
                            "no podrá apartar más clases. Las que ya tiene " +
                            "agendadas no se tocan.\n\nSi después quiere volver " +
                            "a apartar, mándale el link de nuevo: se le genera " +
                            "uno nuevo."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirmarRevocar = false
                        alcance.launch { accesoAgendaRepo.revocar(actual) }
                    }) { Text("Revocar") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmarRevocar = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(alumno?.nombre ?: "Alumno") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { alumno?.let { CabeceraAlumno(it, conteo, totalPagado) } }

            item {
                alumno?.let { actual ->
                    if (actual.modalidad == ModalidadAlumno.REFUERZO) {
                        AvisoRefuerzo()
                    } else {
                        ChecklistEtapas(
                            alumno = actual,
                            onCambiar = { etapa, completada ->
                                vm.cambiarEtapa(actual, etapa, completada)
                            }
                        )
                    }
                }
            }

            item {
                alumno?.let { actual ->
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (actual.terminado) {
                            AssistChip(
                                onClick = {},
                                label = { Text("✅ Terminó") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = Color(0xFFC8E6C9),
                                    labelColor = Color(0xFF1B5E20)
                                )
                            )
                            OutlinedButton(
                                onClick = { vm.marcarTerminado(actual, false) }
                            ) { Text("Reactivar") }
                        } else {
                            FilledTonalButton(
                                onClick = { vm.marcarTerminado(actual, true) }
                            ) { Text("Marcar como terminó") }
                        }
                        OutlinedButton(onClick = {
                            com.carlostamayo.clasealvolante.util.ReportePdf.generarYCompartir(
                                context = contexto,
                                alumno = actual,
                                sesiones = sesiones,
                                clasesTeoria = clasesTeoria,
                                totalPagado = totalPagado
                            )
                        }) { Text("Reporte PDF") }
                        // Le abre WhatsApp a ESTE alumno con su link personal
                        // de agenda, para que aparte él mismo su clase.
                        if (actual.telefono.isNotBlank()) {
                            OutlinedButton(onClick = {
                                alcance.launch {
                                    val url = accesoAgendaRepo.linkPara(actual)
                                    if (url == null) {
                                        LinkAgenda.avisarFallo(contexto)
                                    } else {
                                        contacto.whatsApp(
                                            telefono = actual.telefono,
                                            mensaje = LinkAgenda.mensaje(url, actual.nombre)
                                        )
                                    }
                                }
                            }) { Text("Enviar link de agenda") }
                        }
                        // Solo tiene sentido si ya se le mandó el link alguna
                        // vez: sin token no hay nada que revocar.
                        if (actual.tokenAgenda.isNotBlank()) {
                            OutlinedButton(
                                onClick = { confirmarRevocar = true },
                                colors = androidx.compose.material3.ButtonDefaults
                                    .outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                            ) { Text("Revocar link") }
                        }
                    }
                }
            }

            item {
                Text(
                    "Historial de clases",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (sesiones.isEmpty()) {
                item { Text("Este alumno aún no tiene clases registradas.") }
            } else {
                items(sesiones, key = { it.sesion.id }) { detalle ->
                    SesionHistorialCard(detalle)
                }
            }
        }
    }
}

@Composable
private fun AvisoRefuerzo() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Alumno de refuerzo",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF8D6E00)
            )
            Text(
                "Este alumno solo toma clases adicionales. No tiene checklist " +
                    "ni proceso de etapas.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ChecklistEtapas(
    alumno: AlumnoEntity,
    onCambiar: (EtapaAlumno, Boolean) -> Unit
) {
    val estado = remember(alumno.etapas) { calcularEstado(alumno.etapas) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Avance del proceso",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${estado.completadas}/6 · ${estado.etiqueta}",
                color = estado.color,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
            LinearProgressIndicator(
                progress = { estado.fraccion },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = estado.color,
                trackColor = estado.color.copy(alpha = 0.18f)
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            val fechasEtapas = remember(alumno.etapasFechas) {
                fechasDeEtapas(alumno.etapasFechas)
            }
            EtapaAlumno.TODAS.forEach { etapa ->
                val marcada = etapa.completadaEn(alumno.etapas)
                val fechaMarcada = if (marcada) fechasEtapas[etapa.orden] else null
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCambiar(etapa, !marcada) }
                        .padding(vertical = 4.dp)
                ) {
                    Checkbox(
                        checked = marcada,
                        onCheckedChange = { onCambiar(etapa, it) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = etapa.color,
                            uncheckedColor = etapa.color.copy(alpha = 0.6f)
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(etapa.color)
                    )
                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            "  ${etapa.orden}. ${etapa.titulo}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (marcada) FontWeight.Normal else FontWeight.SemiBold,
                            color = if (marcada)
                                MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )
                        if (fechaMarcada != null) {
                            Text(
                                "  ${fmtEtapa.format(Date(fechaMarcada))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CabeceraAlumno(
    alumno: AlumnoEntity,
    conteo: com.carlostamayo.clasealvolante.data.repository.ConteoClases,
    totalPagado: Long
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(alumno.nombre, fontWeight = FontWeight.Bold)
            if (alumno.createdAt > 0) {
                Text(
                    "Registrado: ${fmtRegistro.format(Date(alumno.createdAt))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val partesCategoria = buildList {
                if (alumno.categoriaCarro.isNotBlank()) add("🚗 ${alumno.categoriaCarro}")
                if (alumno.categoriaMoto.isNotBlank()) add("🏍 ${alumno.categoriaMoto}")
            }
            if (partesCategoria.isNotEmpty()) {
                Text(
                    "Categoría: ${partesCategoria.joinToString("  ·  ")}",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            when (alumno.modalidad) {
                ModalidadAlumno.REFUERZO -> Text(
                    "Modalidad: Refuerzo",
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF8D6E00)
                )
                ModalidadAlumno.RECATEGORIZACION -> Text(
                    "Modalidad: Recategorización",
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF4A148C)
                )
                ModalidadAlumno.NORMAL -> {}
            }
            Text("Tel: ${alumno.telefono.ifBlank { "—" }}")
            Text("Dirección: ${alumno.direccion.ifBlank { "—" }}")
            Text("Profesión: ${alumno.profesion.ifBlank { "—" }}")
            Text(
                "Clases tomadas: ${conteo.total}",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text("🚗 Carro: ${conteo.carro}  ·  🏍 Moto: ${conteo.moto}")
            val totalPrevias = alumno.clasesPreviasCarro + alumno.clasesPreviasMoto
            if (totalPrevias > 0) {
                Text(
                    "($totalPrevias previas + ${conteo.total - totalPrevias} en la app)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (alumno.clasesAsignadasCarro > 0 || alumno.clasesAsignadasMoto > 0) {
                val restantesCarro = (alumno.clasesAsignadasCarro - conteo.carro).coerceAtLeast(0)
                val restantesMoto = (alumno.clasesAsignadasMoto - conteo.moto).coerceAtLeast(0)
                Text(
                    "Paquete asignado: 🚗 ${alumno.clasesAsignadasCarro}  ·  🏍 ${alumno.clasesAsignadasMoto}",
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    "Restantes: 🚗 $restantesCarro  ·  🏍 $restantesMoto",
                    fontWeight = FontWeight.SemiBold,
                    color = if (restantesCarro + restantesMoto == 0)
                        Color(0xFFC62828) else MaterialTheme.colorScheme.primary
                )
            }
            if (alumno.valorPaquete > 0 || totalPagado > 0) {
                val saldo = (alumno.valorPaquete - totalPagado).coerceAtLeast(0)
                Text(
                    "Dinero",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (alumno.valorPaquete > 0) {
                    Text("Paquete: ${formatoCopDetalle(alumno.valorPaquete)}")
                }
                Text("Pagado: ${formatoCopDetalle(totalPagado)}")
                if (alumno.valorPaquete > 0) {
                    Text(
                        if (saldo == 0L) "✅ Paquete pagado por completo"
                        else "Saldo pendiente: ${formatoCopDetalle(saldo)}",
                        fontWeight = FontWeight.SemiBold,
                        color = if (saldo == 0L) Color(0xFF2E7D32) else Color(0xFFC62828)
                    )
                }
            }
            if (alumno.notas.isNotBlank()) {
                Text(
                    "Notas",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(alumno.notas)
            }
        }
    }
}

private fun formatoCopDetalle(valor: Long): String =
    java.text.NumberFormat.getCurrencyInstance(Locale("es", "CO"))
        .apply { maximumFractionDigits = 0 }.format(valor)

private val fmt = SimpleDateFormat("EEE dd MMM yyyy, hh:mm a", Locale("es", "CO"))
private val fmtEtapa = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale("es", "CO"))
private val fmtRegistro = SimpleDateFormat("dd MMM yyyy", Locale("es", "CO"))

@Composable
private fun SesionHistorialCard(detalle: SesionConDetalle) {
    val s = detalle.sesion
    var ampliada by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp)) {
            EvidenciaThumb(
                path = s.fotoEvidenciaPath,
                onClick = { if (s.fotoEvidenciaPath != null) ampliada = true }
            )
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(fmt.format(Date(s.fechaInicio)), fontWeight = FontWeight.SemiBold)
                val emoji = if (s.tipoClase ==
                    com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo.MOTO) "🏍" else "🚗"
                Text("$emoji ${s.tipoClase} · ${s.numeroClases} clase(s) · ${s.duracionMinutos} min")
                detalle.vehiculo?.let { Text("Vehículo: ${it.placa} (${it.tipo})") }
                Text(
                    "Estado: ${s.estado}",
                    color = when (s.estado) {
                        EstadoSesion.TOMADA -> Color(0xFF2E7D32)
                        EstadoSesion.CANCELADA -> Color(0xFFC62828)
                        EstadoSesion.PROGRAMADA -> MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }

    if (ampliada && s.fotoEvidenciaPath != null) {
        VisorEvidencia(path = s.fotoEvidenciaPath, onCerrar = { ampliada = false })
    }
}

@Composable
private fun EvidenciaThumb(path: String?, onClick: () -> Unit) {
    val bitmap by cargarBitmap(path)
    val baseModifier = Modifier
        .size(72.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant)
    val clickableModifier = if (bitmap != null) baseModifier.clickable(onClick = onClick)
    else baseModifier
    Box(modifier = clickableModifier, contentAlignment = Alignment.Center) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Evidencia",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            )
        } else {
            Text("Sin\nfoto", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun VisorEvidencia(path: String, onCerrar: () -> Unit) {
    val bitmap by cargarBitmap(path)
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Evidencia") },
        text = {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Evidencia ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(320.dp)
                )
            } else {
                Text("No se pudo cargar la imagen.")
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("Cerrar") } }
    )
}

/**
 * Decodifica la foto de evidencia desde disco con un sample size razonable
 * para no cargar bitmaps gigantes en memoria. Devuelve un State para que el
 * caller se recomponga cuando termine la carga.
 */
@Composable
private fun cargarBitmap(path: String?): androidx.compose.runtime.State<ImageBitmap?> {
    val state = remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        if (path.isNullOrBlank()) { state.value = null; return@LaunchedEffect }
        val archivo = File(path)
        if (!archivo.exists()) { state.value = null; return@LaunchedEffect }
        val opciones = BitmapFactory.Options().apply { inSampleSize = 2 }
        state.value = runCatching {
            BitmapFactory.decodeFile(archivo.absolutePath, opciones)?.asImageBitmap()
        }.getOrNull()
    }
    return state
}
