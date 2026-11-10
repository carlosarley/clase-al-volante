package com.carlostamayo.clasealvolante.ui.alumnos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.remote.DriveSync

/**
 * Aviso en Terminados cuando alumnos que terminaron hace más de un mes aún
 * tienen fotos de clases en el celular. Pregunta antes de borrarlas: las que
 * ya están en Google Drive quedan allá como respaldo; las que no, se pueden
 * dejar hasta que se suban o borrar igual.
 *
 * Las fotos nunca van a Firebase: viven en el celular y en el Drive del
 * instructor.
 */
@Composable
internal fun TarjetaFotosTerminados(
    total: Int,
    respaldadas: Int,
    onBorrar: (soloRespaldadas: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var preguntando by remember { mutableStateOf(false) }
    val sinRespaldo = total - respaldadas

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (total == 1) "1 foto de clase ocupa espacio"
                else "$total fotos de clases ocupan espacio",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Son de alumnos que terminaron hace más de un mes. Puedes " +
                    "borrarlas del celular; la copia en Google Drive se queda.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
            Button(
                onClick = { preguntando = true },
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null)
                Text(" Liberar espacio")
            }
        }
    }

    if (preguntando) {
        AlertDialog(
            onDismissRequest = { preguntando = false },
            title = { Text("¿Borrar fotos del celular?") },
            text = {
                Text(
                    if (sinRespaldo == 0) {
                        "Las $total ya tienen copia en tu Google Drive, en la " +
                            "carpeta \"${DriveSync.CARPETA_RAIZ}/${DriveSync.SUB_EVIDENCIA}\". " +
                            "Se borran solo del celular."
                    } else {
                        "$respaldadas tienen copia en tu Google Drive y $sinRespaldo " +
                            "todavía no. Para respaldarlas, toca la nube de " +
                            "sincronizar en Inicio (con Drive conectado) y vuelve en " +
                            "unos minutos. Si las borras ahora, esas se pierden."
                    }
                )
            },
            confirmButton = {
                if (sinRespaldo == 0) {
                    TextButton(onClick = { preguntando = false; onBorrar(true) }) {
                        Text("Borrar del celular")
                    }
                } else {
                    TextButton(onClick = { preguntando = false; onBorrar(false) }) {
                        Text("Borrar todas")
                    }
                }
            },
            dismissButton = {
                if (sinRespaldo > 0 && respaldadas > 0) {
                    TextButton(onClick = { preguntando = false; onBorrar(true) }) {
                        Text("Solo las respaldadas")
                    }
                } else {
                    TextButton(onClick = { preguntando = false }) { Text("Cancelar") }
                }
            }
        )
    }
}
