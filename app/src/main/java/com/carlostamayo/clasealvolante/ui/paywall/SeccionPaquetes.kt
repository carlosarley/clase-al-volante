package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.domain.cuenta.PaquetesClases
import kotlinx.coroutines.launch

/**
 * Paquetes de clases que el alumno puede escoger (opcional) en el formulario
 * de inscripción: hasta [PaquetesClases.MAXIMO_PAQUETES], 6, 12 y 20 por
 * defecto.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SeccionPaquetes(
    guardados: List<Int>,
    guardar: suspend (List<Int>) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var borrador by remember { mutableStateOf<List<Int>?>(null) }
    var nuevo by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val paquetes = borrador ?: guardados
    val cambio = borrador != null && borrador != guardados
    val lleno = paquetes.size >= PaquetesClases.MAXIMO_PAQUETES

    fun agregar() {
        val n = nuevo.trim().toIntOrNull()
        aviso = when {
            n == null || n !in PaquetesClases.MIN_CLASES..PaquetesClases.MAX_CLASES ->
                "Escribe un número de clases entre ${PaquetesClases.MIN_CLASES} y " +
                    "${PaquetesClases.MAX_CLASES}."
            n in paquetes -> "Ya tienes un paquete de $n clases."
            else -> {
                borrador = PaquetesClases.limpiar(paquetes + n)
                nuevo = ""
                null
            }
        }
    }

    TarjetaSeccion(
        titulo = "Paquetes de clases",
        descripcion = "El alumno puede escoger uno al inscribirse (es opcional). " +
            "Hasta ${PaquetesClases.MAXIMO_PAQUETES} paquetes. Al aprobarlo, el " +
            "paquete queda asignado en su ficha."
    ) {
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (n in paquetes) {
                InputChip(
                    selected = false,
                    onClick = {
                        borrador = paquetes - n
                        aviso = null
                    },
                    label = { Text("$n clases") },
                    trailingIcon = {
                        Icon(Icons.Rounded.Close, contentDescription = "Quitar $n clases")
                    }
                )
            }
        }
        if (!lleno) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nuevo,
                    onValueChange = { v ->
                        nuevo = v.filter { it.isDigit() }.take(3)
                        aviso = null
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Nuevo paquete") },
                    placeholder = { Text("Ej: 15") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedButton(onClick = ::agregar, enabled = nuevo.isNotBlank()) {
                    Text("Agregar")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = !guardando,
                onClick = {
                    borrador = PaquetesClases.POR_DEFECTO
                    aviso = null
                }
            ) { Text("Restaurar") }
            Button(
                modifier = Modifier.weight(1f),
                enabled = cambio && !guardando,
                onClick = {
                    if (paquetes.isEmpty()) {
                        aviso = "Deja al menos un paquete."
                        return@Button
                    }
                    guardando = true
                    aviso = null
                    scope.launch {
                        val ok = guardar(paquetes)
                        guardando = false
                        aviso = if (ok) {
                            borrador = null
                            "Paquetes guardados."
                        } else {
                            "No se pudo guardar. Revisa tu conexión."
                        }
                    }
                }
            ) { Text(if (guardando) "Guardando…" else "Guardar") }
        }
        aviso?.let {
            Spacer(Modifier.height(8.dp))
            TextoAyuda(it)
        }
    }
}
