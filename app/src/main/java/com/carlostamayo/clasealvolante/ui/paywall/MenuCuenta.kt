package com.carlostamayo.clasealvolante.ui.paywall

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.net.Uri
import com.carlostamayo.clasealvolante.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera

/**
 * Cada subpantalla de "Mi cuenta". El menú principal solo lista estas
 * opciones; al tocar una se abre su contenido sin tener que hacer scroll por
 * todo lo demás.
 */
internal enum class AjusteCuenta(
    val titulo: String,
    val ayuda: String,
    val icono: ImageVector,
    /** Las siluetas del fondo cuando la sección está abierta. */
    val tema: TemaCabecera
) {
    REFERIDOS(
        "Invita y gana",
        "Días sin publicidad por cada instructor que invites.",
        Icons.Rounded.CardGiftcard,
        TemaCabecera.CUENTA
    ),
    CUENTA(
        "Cuenta y licencia",
        "Publicidad, suscripción, sesión y eliminar cuenta.",
        Icons.Rounded.AccountCircle,
        TemaCabecera.CUENTA
    ),
    CLASES(
        "Clases y horarios",
        "Duración de la clase, horario de atención y Pico y Placa.",
        Icons.Rounded.Schedule,
        TemaCabecera.HORARIO
    ),
    RECORDATORIOS(
        "Recordatorios",
        "Avisos antes de cada clase, resumen de la mañana y revisión del día.",
        Icons.Rounded.Notifications,
        TemaCabecera.RECORDATORIOS
    ),
    MENSAJES(
        "Mensajes a tus alumnos",
        "Los textos que se abren escritos en WhatsApp.",
        Icons.AutoMirrored.Rounded.Chat,
        TemaCabecera.MENSAJES
    ),
    FORMULARIO(
        "Formulario de inscripción",
        "Términos y paquetes que ve el alumno al inscribirse.",
        Icons.Rounded.Description,
        TemaCabecera.FORMULARIO
    ),
    CONTACTO(
        "Contacto y navegación",
        "Con qué app abrir WhatsApp y los mapas.",
        Icons.Rounded.Map,
        TemaCabecera.CONTACTO
    ),
    RESPALDO(
        "Respaldo de tus datos",
        "Exporta o importa alumnos, clases y pagos.",
        Icons.Rounded.Backup,
        TemaCabecera.RESPALDO
    )
}

/**
 * Menú de ajustes de "Mi cuenta", agrupado como los Ajustes de Android. La
 * cuenta y la licencia se abren desde la tarjeta de perfil (ver
 * [InicioCuenta]).
 */
@Composable
internal fun MenuCuenta(
    onAbrir: (AjusteCuenta) -> Unit,
    onIrAComoUsar: () -> Unit,
    onVerBienvenida: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GrupoMenu("Comparte la app") {
            ItemAjuste(AjusteCuenta.REFERIDOS, onAbrir)
        }
        GrupoMenu("Tu agenda") {
            ItemAjuste(AjusteCuenta.CLASES, onAbrir)
            SeparadorItem()
            ItemAjuste(AjusteCuenta.RECORDATORIOS, onAbrir)
        }
        GrupoMenu("Tus alumnos") {
            ItemAjuste(AjusteCuenta.MENSAJES, onAbrir)
            SeparadorItem()
            ItemAjuste(AjusteCuenta.FORMULARIO, onAbrir)
        }
        GrupoMenu("La app") {
            ItemAjuste(AjusteCuenta.CONTACTO, onAbrir)
            SeparadorItem()
            ItemAjuste(AjusteCuenta.RESPALDO, onAbrir)
        }
        GrupoMenu("Ayuda") {
            ItemMenu(
                icono = Icons.AutoMirrored.Rounded.HelpOutline,
                titulo = "Cómo usar la app",
                ayuda = "Guía rápida de cada pantalla.",
                onClick = onIrAComoUsar
            )
            SeparadorItem()
            ItemMenu(
                icono = Icons.Rounded.Replay,
                titulo = "Ver de nuevo la bienvenida",
                ayuda = "Repite la introducción y el recorrido de cada pestaña.",
                onClick = onVerBienvenida
            )
        }
        CreditoRyukCat()
    }
}

/** Credito discreto de la agencia; abre ryukcat.click en el navegador. */
@Composable
private fun CreditoRyukCat() {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.credito_ryukcat),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ryukcat.click"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun GrupoMenu(titulo: String?, contenido: @Composable () -> Unit) {
    titulo?.let {
        Text(
            it,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )
    }
    Card(modifier = Modifier.fillMaxWidth()) { Column { contenido() } }
}

@Composable
private fun ItemAjuste(ajuste: AjusteCuenta, onAbrir: (AjusteCuenta) -> Unit) {
    ItemMenu(ajuste.icono, ajuste.titulo, ajuste.ayuda) { onAbrir(ajuste) }
}

@Composable
private fun ItemMenu(
    icono: ImageVector,
    titulo: String,
    ayuda: String,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        headlineContent = { Text(titulo, fontWeight = FontWeight.SemiBold) },
        supportingContent = { Text(ayuda, style = MaterialTheme.typography.bodySmall) },
        trailingContent = {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun SeparadorItem() {
    HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
}
