package com.carlostamayo.clasealvolante.ui.alumnos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.ModalidadAlumno
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.repository.ConteoClases
import com.carlostamayo.clasealvolante.domain.cuenta.ProgresoClases
import com.carlostamayo.clasealvolante.domain.cuenta.SaldoDinero
import com.carlostamayo.clasealvolante.ui.theme.coloresApp
import java.util.Date

/**
 * Ficha del alumno: quién es, cómo va con sus clases y cuánto debe. Cada
 * bloque es una tarjeta aparte para leerlo de un vistazo.
 */
@Composable
internal fun CabeceraAlumno(
    alumno: AlumnoEntity,
    conteo: ConteoClases,
    totalPagado: Long
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TarjetaIdentidad(alumno)
        TarjetaClases(alumno, conteo)
        val dinero = SaldoDinero(alumno.valorPaquete, totalPagado)
        if (dinero.hayMovimiento) TarjetaDinero(dinero)
        if (alumno.notas.isNotBlank()) {
            TarjetaFicha {
                FilaDato(Icons.AutoMirrored.Rounded.Notes, alumno.notas)
            }
        }
    }
}

@Composable
private fun TarjetaFicha(contenido: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            contenido()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaIdentidad(alumno: AlumnoEntity) {
    TarjetaFicha {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val inicial = alumno.nombre.trim().firstOrNull()?.uppercaseChar() ?: '?'
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    inicial.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    alumno.nombre,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (alumno.createdAt > 0) {
                    Text(
                        "Registrado el ${fmtRegistro.format(Date(alumno.createdAt))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        val hayChips = alumno.categoriaCarro.isNotBlank() || alumno.categoriaMoto.isNotBlank() ||
            alumno.modalidad != ModalidadAlumno.NORMAL
        if (hayChips) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (alumno.categoriaCarro.isNotBlank()) CategoriaChip(alumno.categoriaCarro, TipoVehiculo.CARRO)
                if (alumno.categoriaMoto.isNotBlank()) CategoriaChip(alumno.categoriaMoto, TipoVehiculo.MOTO)
                when (alumno.modalidad) {
                    ModalidadAlumno.REFUERZO -> ModalidadChip(
                        "Refuerzo",
                        MaterialTheme.coloresApp.avisoContainer,
                        MaterialTheme.coloresApp.onAvisoContainer
                    )
                    ModalidadAlumno.RECATEGORIZACION -> ModalidadChip(
                        "Recategorización",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    ModalidadAlumno.NORMAL -> {}
                }
            }
        }
        FilaDato(Icons.Rounded.Phone, alumno.telefono.ifBlank { "Sin teléfono" })
        FilaDato(Icons.Rounded.Place, alumno.direccion.ifBlank { "Sin dirección" })
        if (alumno.profesion.isNotBlank()) FilaDato(Icons.Rounded.Work, alumno.profesion)
    }
}

@Composable
private fun FilaDato(icono: ImageVector, texto: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            icono,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TarjetaClases(alumno: AlumnoEntity, conteo: ConteoClases) {
    val carro = ProgresoClases(alumno.clasesAsignadasCarro, conteo.carro)
    val moto = ProgresoClases(alumno.clasesAsignadasMoto, conteo.moto)
    TarjetaFicha {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Clases", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "${conteo.total} tomadas",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val mostrarCarro = carro.tienePaquete || conteo.carro > 0 || alumno.categoriaCarro.isNotBlank()
        val mostrarMoto = moto.tienePaquete || conteo.moto > 0 || alumno.categoriaMoto.isNotBlank()
        if (mostrarCarro) {
            BarraAvance(
                titulo = "Carro",
                progreso = carro,
                color = MaterialTheme.coloresApp.carro,
                fondo = MaterialTheme.coloresApp.carroContainer
            )
        }
        if (mostrarMoto) {
            BarraAvance(
                titulo = "Moto",
                progreso = moto,
                color = MaterialTheme.coloresApp.moto,
                fondo = MaterialTheme.coloresApp.motoContainer
            )
        }
        if (!mostrarCarro && !mostrarMoto) {
            Text(
                "Todavía no tiene clases ni paquete asignado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val previas = alumno.clasesPreviasCarro + alumno.clasesPreviasMoto
        if (previas > 0) {
            Text(
                "Incluye $previas clases tomadas antes de usar la app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BarraAvance(titulo: String, progreso: ProgresoClases, color: Color, fondo: Color) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(titulo, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                if (progreso.tienePaquete) "${progreso.tomadas} de ${progreso.asignadas}"
                else "${progreso.tomadas} · sin paquete",
                style = MaterialTheme.typography.labelLarge
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (progreso.tienePaquete) progreso.fraccion else 0f },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = fondo,
            strokeCap = StrokeCap.Round,
            drawStopIndicator = {}
        )
        if (progreso.tienePaquete) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (progreso.restantes == 0) "Completó su paquete"
                else "Le quedan ${progreso.restantes}",
                style = MaterialTheme.typography.bodySmall,
                color = if (progreso.restantes == 0) MaterialTheme.coloresApp.exito
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TarjetaDinero(dinero: SaldoDinero) {
    TarjetaFicha {
        Text("Dinero", style = MaterialTheme.typography.titleMedium)
        if (dinero.tienePaquete) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (dinero.pagadoCompleto) "Pagado por completo" else "Debe",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        if (dinero.pagadoCompleto) formatoCopDetalle(dinero.valorPaquete)
                        else formatoCopDetalle(dinero.saldo),
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (dinero.pagadoCompleto) MaterialTheme.coloresApp.exito
                        else MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    "${(dinero.fraccionPagada * 100).toInt()} %",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { dinero.fraccionPagada },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.coloresApp.exito,
                trackColor = MaterialTheme.coloresApp.exitoContainer,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {}
            )
            Text(
                "Pagó ${formatoCopDetalle(dinero.pagado)} de ${formatoCopDetalle(dinero.valorPaquete)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                "Pagó ${formatoCopDetalle(dinero.pagado)}. Sin valor de paquete definido.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
