package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.ui.common.EmptyStateAccion
import com.carlostamayo.clasealvolante.ui.common.EmptyState
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.domain.cuenta.Deudor
import com.carlostamayo.clasealvolante.ui.alumnos.CategoriaChip
import com.carlostamayo.clasealvolante.ui.pagos.DeudorCard
import com.carlostamayo.clasealvolante.ui.pagos.TerminadoCard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h1500dp-xxhdpi")
class TemaCapturasTest {

    private val ana = AlumnoEntity(
        id = 1, nombre = "Ana María Rojas", telefono = "3001234567",
        direccion = "Cra 7 # 45-10", profesion = "Docente",
        valorPaquete = 1_200_000, categoriaCarro = "B1", categoriaMoto = "A2",
        terminadoAt = 1_758_000_000_000
    )

    @OptIn(ExperimentalLayoutApi::class)
    @Test
    fun tema() = capturar("tema") {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Clase al Volante", style = MaterialTheme.typography.headlineMedium)
            Text("Título de sección", style = MaterialTheme.typography.titleMedium)
            Text(
                "Texto normal: a las 7:00 a. m. con Ana, ¿confirmó? Sí, ñandú.",
                style = MaterialTheme.typography.bodyMedium
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {}) { Text("Agendar") }
                OutlinedButton(onClick = {}) { Text("Cancelar") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoriaChip("B1", TipoVehiculo.CARRO)
                CategoriaChip("A2", TipoVehiculo.MOTO)
            }
            DeudorCard(Deudor(ana, pagado = 800_000, saldo = 400_000))
            TerminadoCard(ana)
            EmptyState(
                icono = Icons.Rounded.People,
                titulo = "Aún no tienes alumnos",
                descripcion = "Agrega el primero o comparte tu link de inscripción.",
                accion = EmptyStateAccion("Agregar alumno", {})
            )
        }
    }
}
