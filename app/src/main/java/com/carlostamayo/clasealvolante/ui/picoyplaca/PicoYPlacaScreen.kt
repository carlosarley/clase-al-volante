package com.carlostamayo.clasealvolante.ui.picoyplaca

import com.carlostamayo.clasealvolante.ui.common.PantallaConCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasPicoYPlaca
import com.carlostamayo.clasealvolante.data.repository.DisponibilidadRepository
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.picoyplaca.RestriccionRule
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/**
 * Configuración del Pico y Placa.
 *
 * El esquema rota cada enero y cambia de ciudad en ciudad, así que se edita
 * aquí en vez de estar quemado en el código: sin esto tocaría sacar versión
 * nueva de la app cada año, y los instructores de otras ciudades no la podrían
 * usar.
 *
 * Cada cambio republica la disponibilidad, porque afecta qué días se ofrece
 * carro y cuáles moto.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PicoYPlacaScreen(
    preferencias: PreferenciasPicoYPlaca,
    disponibilidad: DisponibilidadRepository,
    onVolver: () -> Unit
) {
    val regla by preferencias.regla.collectAsState()
    val activo by preferencias.activo.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var ciudad by remember(regla.ciudad) { mutableStateOf(regla.ciudad) }

    fun guardar(nueva: RestriccionRule, mensaje: String) {
        preferencias.guardar(nueva)
        scope.launch {
            runCatching { disponibilidad.publicar() }
            snackbar.showSnackbar(mensaje)
        }
    }

    PantallaConCabecera(
        titulo = "Pico y Placa",
        tema = TemaCabecera.PICO_Y_PLACA,
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver"
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Aplicar Pico y Placa", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (activo)
                                    "Los días restringidos no se ofrecen en la agenda."
                                else
                                    "Apagado: todos tus vehículos pueden circular " +
                                        "cualquier día.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = activo,
                            onCheckedChange = {
                                preferencias.guardarActivo(it)
                                scope.launch {
                                    runCatching { disponibilidad.publicar() }
                                    snackbar.showSnackbar(
                                        if (it) "Pico y Placa activado"
                                        else "Pico y Placa desactivado"
                                    )
                                }
                            }
                        )
                    }
                }
            }

            if (!activo) return@LazyColumn

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Ciudad", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Solo es una etiqueta: las reglas que mandan son " +
                                "las de abajo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = ciudad,
                            onValueChange = { ciudad = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Nombre de la ciudad") }
                        )
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.material3.Button(
                            onClick = {
                                val limpia = ciudad.trim()
                                if (limpia.isNotBlank()) {
                                    guardar(
                                        regla.copy(ciudad = limpia),
                                        "Ciudad guardada"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Guardar ciudad") }
                    }
                }
            }

            item {
                DigitosCard(
                    titulo = "Días PARES del mes",
                    explicacion = "Placas restringidas los días 2, 4, 6, 8…",
                    seleccionados = regla.digitosRestringidosDiasPares,
                    onCambiar = { digito ->
                        guardar(
                            regla.copy(
                                digitosRestringidosDiasPares =
                                    alternar(regla.digitosRestringidosDiasPares, digito)
                            ),
                            "Actualizado"
                        )
                    }
                )
            }

            item {
                DigitosCard(
                    titulo = "Días IMPARES del mes",
                    explicacion = "Placas restringidas los días 1, 3, 5, 7…",
                    seleccionados = regla.digitosRestringidosDiasImpares,
                    onCambiar = { digito ->
                        guardar(
                            regla.copy(
                                digitosRestringidosDiasImpares =
                                    alternar(regla.digitosRestringidosDiasImpares, digito)
                            ),
                            "Actualizado"
                        )
                    }
                )
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("¿Qué días aplica?", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Los festivos colombianos quedan libres " +
                                "automáticamente, no hay que marcarlos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DIAS.forEach { dia ->
                                FilterChip(
                                    selected = dia in regla.diasAplicables,
                                    onClick = {
                                        val nuevos = if (dia in regla.diasAplicables)
                                            regla.diasAplicables - dia
                                        else regla.diasAplicables + dia
                                        guardar(
                                            regla.copy(diasAplicables = nuevos),
                                            "Actualizado"
                                        )
                                    },
                                    label = {
                                        Text(
                                            HorarioSemanal.NOMBRES_DIA[dia]
                                                ?.take(3) ?: dia.name.take(3)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Restringir motos", fontWeight = FontWeight.SemiBold)
                            Text(
                                "En Bogotá las motos están exentas. Actívalo " +
                                    "solo si tu ciudad sí las restringe.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = regla.aplicaAMotos,
                            onCheckedChange = {
                                guardar(regla.copy(aplicaAMotos = it), "Actualizado")
                            }
                        )
                    }
                }
            }

            item {
                Text(
                    "Revisa el resultado en Agenda y horarios → Calendario: " +
                        "los días restringidos dejan de ofrecer ese vehículo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val DIAS = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
)

private fun alternar(actuales: Set<Int>, digito: Int): Set<Int> =
    if (digito in actuales) actuales - digito else actuales + digito

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DigitosCard(
    titulo: String,
    explicacion: String,
    seleccionados: Set<Int>,
    onCambiar: (Int) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(titulo, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                explicacion,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (0..9).forEach { digito ->
                    FilterChip(
                        selected = digito in seleccionados,
                        onClick = { onCambiar(digito) },
                        label = { Text(digito.toString()) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (seleccionados.isEmpty()) "Ninguna placa restringida esos días."
                else "Restringidas: " + seleccionados.sorted().joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
