package com.carlostamayo.clasealvolante.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.preferencias.FotoPerfil
import com.carlostamayo.clasealvolante.ui.perfil.RetratoInicio
import java.io.File
import com.carlostamayo.clasealvolante.ui.common.CirculosDeFondo
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import java.time.LocalDate

/** Cómo le va hoy al instructor con el pico y placa. */
enum class EstadoSalida { PUEDE_SALIR, NO_PUEDE_SALIR, SIN_VEHICULOS }

/** El mensaje de pico y placa del saludo: una línea corta y el detalle. */
data class MensajePicoYPlaca(val titulo: String, val detalle: String, val estado: EstadoSalida)

/**
 * Arma el mensaje de pico y placa de hoy. Es pura para poder probarla: no
 * mira el reloj ni los repositorios.
 */
fun mensajePicoYPlaca(
    digitos: Set<Int>?,
    festivo: String?,
    placasRestringidas: List<String>,
    sinVehiculos: Boolean,
    totalVehiculos: Int,
    ciudad: String = ""
): MensajePicoYPlaca {
    val varios = totalVehiculos > 1
    val enCiudad = ciudad.trim().takeIf { it.isNotEmpty() }?.let { " en $it" }.orEmpty()
    if (digitos == null || festivo != null) {
        val motivo = festivo?.let { "Es festivo ($it). " }.orEmpty()
        return when {
            sinVehiculos -> MensajePicoYPlaca(
                "Hoy no hay pico y placa$enCiudad",
                motivo + "Agrega tu carro o moto para revisarlo cada día.",
                EstadoSalida.SIN_VEHICULOS
            )
            else -> MensajePicoYPlaca(
                "Hoy no hay pico y placa$enCiudad",
                motivo + if (varios) "Puedes sacar todos tus vehículos." else "Puedes sacar tu vehículo.",
                EstadoSalida.PUEDE_SALIR
            )
        }
    }
    val placas = "Placas terminadas en ${listaDigitos(digitos)}. "
    return when {
        sinVehiculos -> MensajePicoYPlaca(
            "Hoy hay pico y placa$enCiudad",
            placas + "Agrega tu carro o moto para saber si puede salir.",
            EstadoSalida.SIN_VEHICULOS
        )
        placasRestringidas.isEmpty() -> MensajePicoYPlaca(
            "Hoy hay pico y placa$enCiudad",
            placas + if (varios) "Todos tus vehículos pueden salir." else "Tu vehículo puede salir.",
            EstadoSalida.PUEDE_SALIR
        )
        placasRestringidas.size >= totalVehiculos -> MensajePicoYPlaca(
            "Hoy tienes pico y placa",
            if (placasRestringidas.size == 1) "Tu vehículo ${placasRestringidas.first()} no puede salir."
            else "Ninguno de tus vehículos puede salir (${placasRestringidas.joinToString(", ")}).",
            EstadoSalida.NO_PUEDE_SALIR
        )
        else -> MensajePicoYPlaca(
            "Hoy tienes pico y placa",
            "No puede salir: ${placasRestringidas.joinToString(", ")}. Los demás sí.",
            EstadoSalida.NO_PUEDE_SALIR
        )
    }
}

/** "6, 7, 8, 9 y 0": el cero va al final, como en las placas. */
private fun listaDigitos(digitos: Set<Int>): String {
    val orden = digitos.sortedBy { if (it == 0) 10 else it }.map { it.toString() }
    return if (orden.size == 1) orden.first()
    else orden.dropLast(1).joinToString(", ") + " y " + orden.last()
}

/** "Buenos días, Carlos" con el primer nombre; sin nombre, solo el saludo. */
internal fun saludoConNombre(saludo: String, nombre: String?): String {
    val primero = nombre?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.takeIf { it.isNotBlank() }
    return if (primero == null) saludo else "$saludo, $primero"
}

/**
 * Lo primero del inicio: saludo con el nombre, la fecha y si hoy puede sacar
 * el vehículo, sobre el azul del logo con la mascota al lado. Sin vehículos,
 * toda la tarjeta lleva a agregarlos.
 */
@Composable
internal fun SaludoDelDia(
    saludo: String,
    nombre: String?,
    hoy: LocalDate,
    mensaje: MensajePicoYPlaca,
    onAgregarVehiculo: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** Avatar o foto del instructor; con la inicial sale el zorro. */
    foto: FotoPerfil = FotoPerfil(),
    archivoFoto: File? = null,
    exclusivosPermitidos: Boolean = false
) {
    val forma = RoundedCornerShape(28.dp)
    val sinVehiculos = mensaje.estado == EstadoSalida.SIN_VEHICULOS
    Box(
        modifier
            .fillMaxWidth()
            .clip(forma)
            .background(Brush.linearGradient(MaterialTheme.coloresApp.heroCarro))
            .then(if (sinVehiculos) Modifier.clickable(onClick = onAgregarVehiculo) else Modifier)
    ) {
        CirculosDeFondo(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            // La mascota "se asoma" por encima de la franja del pico y placa.
            Box(Modifier.fillMaxWidth().heightIn(min = 136.dp)) {
                // Baja 22dp y queda detrás de la franja: los hombros (y el corte
                // redondo de algunos avatares) se esconden y nada se sale.
                RetratoInicio(
                    foto = foto,
                    archivoFoto = archivoFoto,
                    exclusivosPermitidos = exclusivosPermitidos,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(y = 22.dp)
                        .padding(end = 8.dp, top = 14.dp)
                        .size(width = 120.dp, height = 132.dp)
                )
                Column(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp, top = 16.dp, bottom = 12.dp, end = 132.dp)
                ) {
                    Text(
                        fechaLarga(hoy),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        saludoConNombre(saludo, nombre),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            FranjaSalida(mensaje, Modifier.padding(horizontal = 12.dp))
        }
    }
}

@Composable
private fun FranjaSalida(mensaje: MensajePicoYPlaca, modifier: Modifier = Modifier) {
    // En oscuro, azul apagado en vez de blanco lleno (encandila). Siempre
    // sólida: el personaje queda detrás y no se debe transparentar.
    val oscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val icono = when (mensaje.estado) {
        EstadoSalida.PUEDE_SALIR -> Icons.Rounded.CheckCircle
        EstadoSalida.NO_PUEDE_SALIR -> Icons.Rounded.DoNotDisturbOn
        EstadoSalida.SIN_VEHICULOS -> Icons.Rounded.Traffic
    }
    val (fondo, texto) = when {
        mensaje.estado == EstadoSalida.NO_PUEDE_SALIR && oscuro -> Color(0xFF6E2A28) to Color(0xFFFFDAD6)
        mensaje.estado == EstadoSalida.NO_PUEDE_SALIR -> Color(0xFFFFE1DC) to Color(0xFF7A1410)
        oscuro -> Color(0xFF2A4C8C) to Color.White
        else -> Color(0xFFF4F7FF) to Color(0xFF0A3A8A)
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(fondo)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icono, contentDescription = null, tint = texto, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(mensaje.titulo, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = texto)
            Text(mensaje.detalle, style = MaterialTheme.typography.bodySmall, color = texto)
        }
        if (mensaje.estado == EstadoSalida.SIN_VEHICULOS) {
            Icon(Icons.Rounded.Add, contentDescription = "Agregar vehículo", tint = texto)
        }
    }
}
