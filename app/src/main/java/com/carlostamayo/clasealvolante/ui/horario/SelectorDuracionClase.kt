package com.carlostamayo.clasealvolante.ui.horario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.domain.agenda.HorarioSemanal
import com.carlostamayo.clasealvolante.domain.agenda.LimitesReserva

/**
 * Chips con las duraciones comunes y "Otra…" para escribir los minutos a
 * mano. Si la duración guardada no es una de las comunes, el chip "Otra"
 * sale marcado con ese valor.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorDuracionClase(
    minutos: Int,
    onCambiar: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var escribiendo by remember { mutableStateOf(false) }
    val esComun = minutos in HorarioSemanal.OPCIONES_MINUTOS_POR_CLASE

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorarioSemanal.OPCIONES_MINUTOS_POR_CLASE.forEach { opcion ->
            FilterChip(
                selected = opcion == minutos,
                onClick = { if (opcion != minutos) onCambiar(opcion) },
                label = { Text(etiquetaDuracion(opcion)) }
            )
        }
        FilterChip(
            selected = !esComun,
            onClick = { escribiendo = true },
            label = { Text(if (esComun) "Otra…" else etiquetaDuracion(minutos)) }
        )
    }

    if (escribiendo) {
        DialogoDuracion(
            inicial = minutos,
            onConfirmar = {
                escribiendo = false
                if (it != minutos) onCambiar(it)
            },
            onCancelar = { escribiendo = false }
        )
    }
}

/** "45 min", "1 h", "1 h 30". */
fun etiquetaDuracion(minutos: Int): String = LimitesReserva.duracionTexto(1, minutos)

/** Minutos escritos a mano, o null si no es un número dentro del rango. */
internal fun validarDuracion(texto: String): Int? = texto.trim().toIntOrNull()
    ?.takeIf { it in HorarioSemanal.MIN_MINUTOS_POR_CLASE..HorarioSemanal.MAX_MINUTOS_POR_CLASE }

@Composable
private fun DialogoDuracion(inicial: Int, onConfirmar: (Int) -> Unit, onCancelar: () -> Unit) {
    var texto by remember { mutableStateOf(inicial.toString()) }
    val valor = validarDuracion(texto)
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Duración de cada clase") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { nuevo -> texto = nuevo.filter(Char::isDigit).take(3) },
                label = { Text("Minutos") },
                singleLine = true,
                isError = valor == null,
                supportingText = {
                    Text(
                        "Entre ${HorarioSemanal.MIN_MINUTOS_POR_CLASE} y " +
                            "${HorarioSemanal.MAX_MINUTOS_POR_CLASE} minutos."
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            TextButton(onClick = { valor?.let(onConfirmar) }, enabled = valor != null) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}
