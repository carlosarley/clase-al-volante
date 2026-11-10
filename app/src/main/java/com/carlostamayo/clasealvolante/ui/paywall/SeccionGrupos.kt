package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasGrupos
import com.carlostamayo.clasealvolante.domain.avisos.EnlacesGrupos
import com.carlostamayo.clasealvolante.domain.avisos.GruposAlumnos

/** Pasos para crear la comunidad, para el instructor que nunca lo ha hecho. */
internal const val GUIA_GRUPOS =
    "1. En WhatsApp abre la pestaña Comunidades → Nueva comunidad. Ponle tu nombre, " +
        "por ejemplo \"Clases con (tu nombre)\".\n" +
        "2. Dentro de la comunidad crea tres grupos: \"Avisos carro 🚗\", " +
        "\"Avisos moto 🏍\" y uno general para que los alumnos conversen.\n" +
        "3. En los dos de avisos: Configuración del grupo → Enviar mensajes → Solo " +
        "administradores. Así solo tú escribes y nadie ve el número de los demás.\n" +
        "4. En cada grupo toca Invitar con enlace → Copiar enlace y pégalo abajo.\n\n" +
        "Si solo das clases de carro, deja vacío el de moto (y al revés)."

/**
 * Enlaces de los grupos de WhatsApp. Con ellos: los horarios libres se mandan
 * en un solo envío, los alumnos nuevos reciben los grupos con su link de
 * agenda y, al terminar, la invitación a quedarse en la comunidad general.
 */
@Composable
internal fun SeccionGrupos(grupos: PreferenciasGrupos) {
    val guardados by grupos.enlaces.collectAsState()
    var carro by remember(guardados) { mutableStateOf(guardados.carro) }
    var moto by remember(guardados) { mutableStateOf(guardados.moto) }
    var general by remember(guardados) { mutableStateOf(guardados.general) }
    var verGuia by remember { mutableStateOf(!guardados.hayAlguno) }
    var aviso by remember { mutableStateOf<String?>(null) }

    val limpios = listOf(carro, moto, general).map(GruposAlumnos::limpiarEnlace)
    val validos = limpios.none { it == null }
    val nuevos = EnlacesGrupos(limpios[0].orEmpty(), limpios[1].orEmpty(), limpios[2].orEmpty())

    TarjetaSeccion(
        titulo = "Grupos de WhatsApp",
        descripcion = "Opcional. Con un grupo de avisos mandas un horario libre en un solo " +
            "envío; los alumnos nuevos reciben los enlaces con su link de agenda y, al " +
            "terminar, la invitación al grupo general."
    ) {
        TextButton(onClick = { verGuia = !verGuia }) {
            Text(if (verGuia) "Ocultar cómo crearlos" else "¿Cómo los creo?")
        }
        if (verGuia) {
            Text(GUIA_GRUPOS, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
        }
        CampoEnlace("Grupo de avisos de carro 🚗", carro, limpios[0] == null) { carro = it; aviso = null }
        CampoEnlace("Grupo de avisos de moto 🏍", moto, limpios[1] == null) { moto = it; aviso = null }
        CampoEnlace("Grupo general 💬", general, limpios[2] == null) { general = it; aviso = null }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                grupos.guardar(nuevos)
                aviso = "Grupos guardados. Invita a tus alumnos actuales desde Avisos → " +
                    "Invitar a mis grupos."
            },
            enabled = validos && nuevos != guardados,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar grupos", maxLines = 1) }
        aviso?.let {
            Spacer(Modifier.height(8.dp))
            TextoAyuda(it)
        }
    }
}

@Composable
private fun CampoEnlace(titulo: String, valor: String, invalido: Boolean, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = invalido,
        label = { Text(titulo) },
        placeholder = { Text("https://chat.whatsapp.com/…") },
        supportingText = { if (invalido) Text("Pega el enlace de invitación del grupo.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
    )
}
