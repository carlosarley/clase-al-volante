package com.carlostamayo.clasealvolante.ui.paywall

import com.carlostamayo.clasealvolante.ui.recorrido.ObjetivoRecorrido
import com.carlostamayo.clasealvolante.ui.recorrido.objetivoRecorrido
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.foundation.border
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.ui.perfil.AvatarPerfil
import java.io.File
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.R
import com.carlostamayo.clasealvolante.ui.theme.coloresApp

/**
 * Lo primero que se ve en "Mi cuenta": quién eres y si tienes publicidad
 * (tarjeta azul), tus vehículos y después el menú de ajustes. Sin estado
 * propio, para poder dibujarlo en las capturas.
 */
@Composable
internal fun InicioCuenta(
    nombre: String?,
    correo: String,
    estadoLicencia: String,
    sinPublicidad: Boolean,
    carros: Int,
    motos: Int,
    onAbrir: (AjusteCuenta) -> Unit,
    onIrAVehiculos: () -> Unit,
    onIrAComoUsar: () -> Unit,
    onVerBienvenida: () -> Unit,
    foto: FotoPerfil = FotoPerfil(),
    archivoFoto: File? = null,
    onEditarFoto: () -> Unit = {},
    /** Si esta cuenta puede usar los avatares personales. */
    exclusivosPermitidos: Boolean = false,
    onCerrarSesion: () -> Unit = {}
) {
    var confirmarSalida by remember { mutableStateOf(false) }
    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
            title = { Text("¿Cerrar sesión?") },
            text = {
                Text(
                    "Tus alumnos, clases, pagos y horario quedan guardados en la nube. " +
                        "Vuelven en cuanto entres otra vez con tu cuenta de Google."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmarSalida = false
                        onCerrarSesion()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Cerrar sesión") }
            },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text("Cancelar") } }
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.CUENTA_PERFIL)) {
            TarjetaPerfil(
                nombre, correo, estadoLicencia, sinPublicidad, foto, archivoFoto, onEditarFoto, exclusivosPermitidos
            ) {
                onAbrir(AjusteCuenta.CUENTA)
            }
        }
        Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.CUENTA_VEHICULOS)) {
            TarjetaVehiculos(carros, motos, onIrAVehiculos)
        }
        Box(Modifier.objetivoRecorrido(ObjetivoRecorrido.CUENTA_AJUSTES)) {
            MenuCuenta(onAbrir = onAbrir, onIrAComoUsar = onIrAComoUsar, onVerBienvenida = onVerBienvenida)
        }
        // Al final y en rojo: visible, pero lejos de donde se toca a diario.
        OutlinedButton(
            onClick = { confirmarSalida = true },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp),
            shape = CircleShape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Cerrar sesión", fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Tarjeta azul con la inicial, el nombre, el correo y el estado de la licencia. */
@Composable
private fun TarjetaPerfil(
    nombre: String?,
    correo: String,
    estadoLicencia: String,
    sinPublicidad: Boolean,
    foto: FotoPerfil,
    archivoFoto: File?,
    onEditarFoto: () -> Unit,
    exclusivosPermitidos: Boolean,
    onClick: () -> Unit
) {
    val titulo = nombre?.takeIf { it.isNotBlank() } ?: correo.substringBefore('@')
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro))
            .clickable(onClick = onClick)
    ) {
        // Volante del logo, grande y tenue, asomado por la derecha.
        Icon(
            painterResource(R.drawable.logo_volante),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.10f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 36.dp)
                .size(150.dp)
                .rotate(18f)
        )
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Foto con aro blanco y un botoncito de cámara para cambiarla.
                Box(Modifier.clickable(onClick = onEditarFoto)) {
                    AvatarPerfil(
                        foto, titulo, 68.dp,
                        Modifier.border(3.dp, Color.White, CircleShape),
                        archivoFoto = archivoFoto,
                        exclusivosPermitidos = exclusivosPermitidos
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.PhotoCamera,
                            contentDescription = "Cambiar foto de perfil",
                            tint = MaterialTheme.coloresApp.heroCarro.last(),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        titulo,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        correo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    // A la vista: el botoncito de la cámara solo no se notaba.
                    Surface(
                        onClick = onEditarFoto,
                        shape = CircleShape,
                        color = Color.White,
                        contentColor = MaterialTheme.coloresApp.heroCarro.last()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Face, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cambiar avatar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f), contentColor = Color.White) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (sinPublicidad) Icons.Rounded.Verified else Icons.Rounded.Campaign,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(estadoLicencia, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Acceso a Vehículos, con la foto del carro y cuántos hay de cada tipo. */
@Composable
private fun TarjetaVehiculos(carros: Int, motos: Int, onClick: () -> Unit) {
    val resumen = when {
        carros == 0 && motos == 0 -> "Agrega tu carro o moto"
        else -> listOfNotNull(
            carros.takeIf { it > 0 }?.let { if (it == 1) "1 carro" else "$it carros" },
            motos.takeIf { it > 0 }?.let { if (it == 1) "1 moto" else "$it motos" }
        ).joinToString(" · ")
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(width = 96.dp, height = 64.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painterResource(R.drawable.hero_carro),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.padding(horizontal = 6.dp).fillMaxWidth()
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Mis vehículos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(resumen, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Placas y Pico y Placa",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
