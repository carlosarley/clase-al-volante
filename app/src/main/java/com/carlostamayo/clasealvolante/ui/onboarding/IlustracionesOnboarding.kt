package com.carlostamayo.clasealvolante.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.PhotoCamera
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.data.preferencias.TipoFotoPerfil
import com.carlostamayo.clasealvolante.ui.perfil.AvatarPerfil

/*
 * Dibujos de la bienvenida: versiones simplificadas de las pantallas reales,
 * con datos de ejemplo. Usan los colores del tema, así se ven bien en claro
 * y en oscuro sin imágenes aparte.
 */

/** Amarillo de las placas colombianas. */
private val AmarilloPlaca = Color(0xFFFFD23F)

@Composable
internal fun IlustracionBienvenida() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(104.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.logo_volante),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(68.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                Icons.Rounded.CalendarMonth to "Agenda",
                Icons.Rounded.People to "Alumnos",
                Icons.Rounded.Payments to "Pagos"
            ).forEach { (icono, texto) -> Insignia(icono, texto) }
        }
    }
}

@Composable
internal fun IlustracionCalendario() {
    Tarjeta {
        Text("Septiembre", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("L" to 21, "M" to 22, "M" to 23, "J" to 24, "V" to 25, "S" to 26, "D" to 27)
                .forEach { (letra, numero) ->
                    val hoy = numero == 23
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(letra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (hoy) MaterialTheme.colorScheme.primary else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$numero",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hoy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
        }
        Spacer(Modifier.height(12.dp))
        FilaClase("8:00", "Laura Gómez · Carro", MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(6.dp))
        FilaClase("10:00", "Julián Pérez · Moto", MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun IlustracionPicoYPlaca() {
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Traffic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Hoy en Bogotá", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("No salen:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf("6", "7", "8", "9", "0").forEach {
                Box(
                    Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FilaPlaca("ABC 123", "Puede salir", MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(6.dp))
        FilaPlaca("JKL 480", "Con restricción", MaterialTheme.colorScheme.error)
    }
}

/** Tres avatares en distintos colores y el botón de selfie. */
@Composable
internal fun IlustracionPerfil() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AvatarPerfil(FotoPerfil(TipoFotoPerfil.AVATAR, avatar = "instructor_3", color = 3), "C", 64.dp)
            AvatarPerfil(FotoPerfil(TipoFotoPerfil.AVATAR, avatar = "instructora_1", color = 0), "C", 96.dp)
            AvatarPerfil(FotoPerfil(TipoFotoPerfil.AVATAR, avatar = "gato", color = 1), "C", 64.dp)
        }
        Spacer(Modifier.height(16.dp))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tomar selfie", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun IlustracionIngresos() {
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Septiembre 2026",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(12.dp)
        ) {
            Text("Total del mes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                "$ 1.250.000",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Spacer(Modifier.height(10.dp))
        FilaPago("Laura Gómez", "$ 300.000")
        FilaPago("Julián Pérez", "$ 150.000")
    }
}

@Composable
internal fun IlustracionAlumno() {
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text("L", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Laura Gómez", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Carro · B1", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Clase 6 de 10 de su paquete", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Barra(0.6f)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonRedondo(Icons.Rounded.Phone)
            BotonRedondo(Icons.AutoMirrored.Rounded.Chat)
        }
    }
}

@Composable
internal fun IlustracionAgendaAlumno() {
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Apartar una clase", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Tus próximas clases", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        FilaClase("Jue 25", "8:00 a. m. · Carro", MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(12.dp))
        Text("Horarios libres", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Hora("7:00", HoraEstado.Libre)
            Hora("9:00", HoraEstado.Elegida)
            Hora("11:00", HoraEstado.Ocupada)
            Hora("2:00", HoraEstado.Libre)
        }
    }
}

// --- Piezas pequeñas -------------------------------------------------------

@Composable
private fun Tarjeta(contenido: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Column(Modifier.padding(16.dp), content = contenido)
    }
}

@Composable
private fun Insignia(icono: ImageVector, texto: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(6.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun FilaClase(hora: String, detalle: String, color: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(4.dp).height(36.dp).background(color))
        Spacer(Modifier.width(10.dp))
        Text(hora, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(10.dp))
        Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FilaPlaca(placa: String, estado: String, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(AmarilloPlaca)
                .border(1.5.dp, Color.Black, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(placa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.Black)
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(estado, style = MaterialTheme.typography.bodySmall, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FilaPago(nombre: String, monto: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(monto, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Barra(avance: Float, alto: Dp = 8.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(alto)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            Modifier
                .fillMaxWidth(avance)
                .height(alto)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun BotonRedondo(icono: ImageVector) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
    }
}

private enum class HoraEstado { Libre, Elegida, Ocupada }

@Composable
private fun Hora(texto: String, estado: HoraEstado) {
    val forma = RoundedCornerShape(8.dp)
    val (fondo, letra) = when (estado) {
        HoraEstado.Elegida -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        HoraEstado.Libre -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.primary
        HoraEstado.Ocupada -> MaterialTheme.colorScheme.surfaceContainer to MaterialTheme.colorScheme.outline
    }
    Box(
        Modifier
            .clip(forma)
            .background(fondo)
            .border(1.dp, if (estado == HoraEstado.Libre) MaterialTheme.colorScheme.outlineVariant else Color.Transparent, forma)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            color = letra,
            textDecoration = if (estado == HoraEstado.Ocupada) TextDecoration.LineThrough else null
        )
    }
}
