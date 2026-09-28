package com.carlostamayo.clasealvolante.ui.contacto

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * "¡Juan terminó sus clases!": ofrece mandarle el pedido de reseña ya
 * redactado. Se muestra el texto para que el instructor sepa qué va a salir.
 */
@Composable
fun DialogoPedirResena(
    nombreAlumno: String,
    mensaje: String,
    onEnviar: () -> Unit,
    onCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("¡${nombreAlumno.trim().substringBefore(' ')} terminó sus clases! 🎉") },
        text = {
            Column {
                Text("¿Le pides una reseña? Se abre WhatsApp con este mensaje:")
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        mensaje,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = { Button(onClick = onEnviar) { Text("Enviar por WhatsApp") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Ahora no") } }
    )
}
