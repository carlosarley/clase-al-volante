package com.carlostamayo.clasealvolante.ui.paywall

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.AppContainer
import com.carlostamayo.clasealvolante.data.notifications.PreferenciasNotificacion
import com.carlostamayo.clasealvolante.ui.horario.SelectorDuracionClase
import com.carlostamayo.clasealvolante.ui.horario.etiquetaDuracion
import com.carlostamayo.clasealvolante.util.RespaldoDatos
import kotlinx.coroutines.launch

/** Duración de cada clase, horario de atención y Pico y Placa. */
@Composable
internal fun SeccionClases(
    container: AppContainer,
    onIrAHorario: () -> Unit,
    onIrAPicoYPlaca: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val minutosPorClase by container.preferenciasHorario.minutosPorClase.collectAsState()

    TarjetaSeccion(
        titulo = "Duración de cada clase",
        descripcion = "Aplica a las clases que agendes de aquí en adelante y a lo que " +
            "ven tus alumnos en su link de agenda."
    ) {
        Spacer(Modifier.height(12.dp))
        SelectorDuracionClase(minutosPorClase, onCambiar = { minutos ->
            container.preferenciasHorario.guardarMinutosPorClase(minutos)
            scope.launch {
                // Los horarios publicados se arman con la duración: se republican.
                runCatching { container.disponibilidadRepository.publicar() }
                Toast.makeText(
                    context,
                    "Clases de ${etiquetaDuracion(minutos)}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })
    }

    TarjetaSeccion(
        titulo = "Horarios de atención",
        descripcion = "Las horas que declares aquí son las únicas que el " +
            "alumno ve en tu página de reservas."
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onIrAHorario, modifier = Modifier.fillMaxWidth()) {
            Text("Configurar mis horarios")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onIrAPicoYPlaca, modifier = Modifier.fillMaxWidth()) {
            Text("Configurar Pico y Placa")
        }
    }
}

/** Archivo con los datos del instructor para guardarlo o cargarlo en otra cuenta. */
@Composable
internal fun SeccionRespaldo() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    TarjetaSeccion(
        titulo = "Respaldo de tus datos",
        descripcion = "Genera un archivo con tus alumnos, clases, pagos y " +
            "teoría para guardarlo donde quieras. Las fotos no " +
            "van incluidas: esas ya están en tu Drive. Con " +
            "\"Importar\" lo vuelves a cargar, incluso en otra cuenta."
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                scope.launch {
                    if (!RespaldoDatos.generarYCompartir(context)) {
                        Toast.makeText(
                            context, "No se pudo generar el respaldo.", Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Exportar respaldo") }
        Spacer(Modifier.height(8.dp))
        BotonImportarRespaldo()
    }
}

/**
 * Recordatorio de cada clase, aviso al alumno y revisión de evidencias.
 * Maneja su propio estado y sus selectores de hora.
 */
@Composable
internal fun SeccionRecordatorios(container: AppContainer) {
    val prefs = container.preferenciasNotificacion
    val scope = rememberCoroutineScope()

    val minutosAntes by prefs.minutosAntes.collectAsState()
    val evidenciaHora by prefs.evidenciaHora.collectAsState()
    val evidenciaMinuto by prefs.evidenciaMinuto.collectAsState()
    val minutosAvisoAlumno by prefs.minutosAvisoAlumno.collectAsState()
    val minutosListoAntes by prefs.minutosListoAntes.collectAsState()
    val resumenHora by prefs.resumenHora.collectAsState()
    val resumenMinuto by prefs.resumenMinuto.collectAsState()
    val resumenActivo by prefs.resumenActivo.collectAsState()
    var mostrarPickerResumen by remember { mutableStateOf(false) }
    var mostrarPickerEvidencia by remember { mutableStateOf(false) }

    val reprogramar: () -> Unit = {
        scope.launch { container.sesionRepository.reprogramarRecordatoriosPendientes() }
    }

    TarjetaSeccion(
        titulo = "Recordatorio de cada clase",
        descripcion = "¿Cuánto antes quieres recibir el recordatorio de cada clase?"
    ) {
        Spacer(Modifier.height(12.dp))
        SelectorChips(opcionesMinutos(PreferenciasNotificacion.OPCIONES_MINUTOS), minutosAntes) {
            prefs.guardarMinutosAntes(it)
            reprogramar()
        }
        Spacer(Modifier.height(8.dp))
        TextoAyuda("Actualmente: $minutosAntes minutos antes.")

    }

    TarjetaSeccion(
        titulo = "Aviso al alumno",
        descripcion = "Antes de cada clase te llega una notificación con el " +
            "mensaje ya escrito y un botón que abre WhatsApp " +
            "con el alumno: solo le das enviar. El texto se edita " +
            "(o se apaga) en \"Mensajes a tus alumnos\"."
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Resumen de la mañana",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                TextoAyuda(
                    "Un solo aviso con todos los alumnos del día, " +
                        "para despacharlos de una sentada."
                )
            }
            Switch(
                checked = resumenActivo,
                onCheckedChange = {
                    prefs.guardarResumenActivo(it)
                    container.resumenDiario.reprogramar()
                }
            )
        }
        if (resumenActivo) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { mostrarPickerResumen = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Llega a las " + formatoHora12(resumenHora, resumenMinuto))
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("¿Cuánto antes te lo recordamos?", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        SelectorChips(
            opcionesMinutos(PreferenciasNotificacion.OPCIONES_MINUTOS), minutosAvisoAlumno
        ) {
            prefs.guardarMinutosAvisoAlumno(it)
            reprogramar()
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "¿Cuánto antes debe estar listo el alumno?",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        SelectorChips(
            opcionesMinutos(PreferenciasNotificacion.OPCIONES_LISTO_ANTES), minutosListoAntes
        ) {
            prefs.guardarMinutosListoAntes(it)
            scope.launch {
                // Este número también sale en la página de reservas, así que
                // la republicamos.
                container.disponibilidadRepository.publicar()
                container.sesionRepository.reprogramarRecordatoriosPendientes()
            }
        }

    }

    TarjetaSeccion(
        titulo = "Revisión de evidencias del día",
        descripcion = "A la hora que elijas, te preguntamos por las clases " +
            "del día que siguen sin evidencia: si se tomaron, " +
            "reprogramaron o cancelaron."
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { mostrarPickerEvidencia = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Hora actual: " + formatoHora12(evidenciaHora, evidenciaMinuto))
        }
    }

    if (mostrarPickerResumen) {
        HoraDialog(
            titulo = "Hora del resumen",
            horaInicial = resumenHora,
            minutoInicial = resumenMinuto,
            onConfirmar = { h, m ->
                prefs.guardarResumenHora(h, m)
                container.resumenDiario.reprogramar()
                mostrarPickerResumen = false
            },
            onCancelar = { mostrarPickerResumen = false }
        )
    }

    if (mostrarPickerEvidencia) {
        HoraDialog(
            titulo = "Hora de la revisión",
            horaInicial = evidenciaHora,
            minutoInicial = evidenciaMinuto,
            onConfirmar = { h, m ->
                prefs.guardarHoraEvidencia(h, m)
                container.recordatorioEvidenciaDiaria.reprogramar()
                mostrarPickerEvidencia = false
            },
            onCancelar = { mostrarPickerEvidencia = false }
        )
    }
}

private fun opcionesMinutos(opciones: List<Int>): List<Pair<Int, String>> =
    opciones.map { it to "$it min" }
