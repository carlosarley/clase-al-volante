package com.carlostamayo.clasealvolante.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Diálogo de formulario: cabecera fija arriba, cuerpo con scroll en el medio y
 * los botones fijos abajo, en una tarjeta que ocupa casi todo el ancho.
 *
 * Los formularios largos de la app (alumno nuevo, agendar clase) vivían en un
 * `AlertDialog`: columna angosta, doce campos iguales uno debajo del otro y
 * ninguna pista de qué va con qué. Acá el ancho es el de la pantalla, el
 * título no se va con el scroll y el contenido se agrupa con
 * [SeccionFormulario].
 *
 * @param acciones botones del pie, de izquierda a derecha (cancelar primero).
 */
@Composable
fun DialogoFormulario(
    titulo: String,
    onCerrar: () -> Unit,
    acciones: @Composable RowScope.() -> Unit,
    subtitulo: String? = null,
    icono: ImageVector? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    // Se acota la altura para que el diálogo no tape las barras del sistema y
    // para que el cuerpo (y solo el cuerpo) sea el que scrollea.
    val alturaMaxima = (LocalConfiguration.current.screenHeightDp * 0.92f).dp

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = alturaMaxima)
        ) {
            Column {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (icono != null) {
                            Icon(
                                icono,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 12.dp).size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                titulo,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (subtitulo != null) {
                                Text(
                                    subtitulo,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        IconButton(onClick = onCerrar) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        // fill = false: un formulario corto no estira la
                        // tarjeta hasta el tope de la pantalla.
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    contenido()
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    acciones()
                }
            }
        }
    }
}

/**
 * Grupo de campos con su título, como las secciones del formulario web: una
 * etiqueta en color con una línea que la acompaña hasta el borde.
 */
@Composable
fun SeccionFormulario(
    titulo: String,
    icono: ImageVector? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icono != null) {
                Icon(
                    icono,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                titulo,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
        contenido()
    }
}

/** Qué tan grave es un [AvisoFormulario]. */
enum class TonoAviso {
    /** No se puede guardar así (choque de horario). */
    BLOQUEO,

    /** Se puede guardar, pero conviene saberlo (Pico y Placa, topes). */
    ADVERTENCIA,

    /** Dato de contexto, sin problema (el día está congelado). */
    INFO
}

/**
 * Aviso dentro de un formulario, en su propio recuadro de color. Antes eran
 * líneas de texto rojo suelto entre los campos y se confundía un "ojo con
 * esto" con un "esto no se puede guardar".
 */
@Composable
fun AvisoFormulario(
    texto: String,
    tono: TonoAviso,
    simbolo: String = when (tono) {
        TonoAviso.BLOQUEO -> "⛔"
        TonoAviso.ADVERTENCIA -> "⚠"
        TonoAviso.INFO -> "ℹ"
    }
) {
    val fondo = when (tono) {
        TonoAviso.BLOQUEO -> MaterialTheme.colorScheme.errorContainer
        TonoAviso.ADVERTENCIA -> MaterialTheme.colorScheme.tertiaryContainer
        TonoAviso.INFO -> MaterialTheme.colorScheme.secondaryContainer
    }
    val tinta = when (tono) {
        TonoAviso.BLOQUEO -> MaterialTheme.colorScheme.onErrorContainer
        TonoAviso.ADVERTENCIA -> MaterialTheme.colorScheme.onTertiaryContainer
        TonoAviso.INFO -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = fondo,
        contentColor = tinta,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(simbolo)
            Text(texto, style = MaterialTheme.typography.bodySmall)
        }
    }
}
