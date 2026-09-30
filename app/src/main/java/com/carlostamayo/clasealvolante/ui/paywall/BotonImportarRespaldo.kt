package com.carlostamayo.clasealvolante.ui.paywall

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.carlostamayo.clasealvolante.util.ImportarRespaldo
import com.carlostamayo.clasealvolante.util.RespaldoInvalidoException
import kotlinx.coroutines.launch

/**
 * "Importar respaldo": primero explica que solo suma (nunca borra), después
 * abre el selector de archivos y al final dice cuánto entró.
 */
@Composable
internal fun BotonImportarRespaldo() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmando by remember { mutableStateOf(false) }
    var importando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<Pair<String, String>?>(null) }

    val elegirArchivo = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        importando = true
        scope.launch {
            resultado = try {
                "Respaldo importado" to
                    ImportarRespaldo.resumen(ImportarRespaldo.importar(context, uri))
            } catch (e: RespaldoInvalidoException) {
                "No se pudo importar" to (e.message ?: "El archivo no es válido.")
            } catch (e: Exception) {
                "No se pudo importar" to "Algo falló al leer el archivo. Intenta de nuevo."
            } finally {
                importando = false
            }
        }
    }

    OutlinedButton(
        onClick = { confirmando = true },
        enabled = !importando,
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (importando) "Importando…" else "Importar respaldo") }

    if (confirmando) {
        AlertDialog(
            onDismissRequest = { confirmando = false },
            title = { Text("Importar respaldo") },
            text = {
                Text(
                    "Elige el archivo .json que exportaste. Solo se agrega lo que " +
                        "no esté ya en la app: no se borra ni se cambia nada de lo que " +
                        "tienes. Después se sube solo a tu cuenta."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmando = false
                    // Sin filtro de tipo: WhatsApp y Drive a veces guardan el
                    // .json con otro tipo y no aparecería. El lector lo valida.
                    elegirArchivo.launch(arrayOf("*/*"))
                }) { Text("Elegir archivo") }
            },
            dismissButton = { TextButton(onClick = { confirmando = false }) { Text("Cancelar") } }
        )
    }

    resultado?.let { (titulo, mensaje) ->
        AlertDialog(
            onDismissRequest = { resultado = null },
            title = { Text(titulo) },
            text = { Text(mensaje) },
            confirmButton = { TextButton(onClick = { resultado = null }) { Text("Entendido") } }
        )
    }
}
