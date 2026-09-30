package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.data.repository.ConteoClases
import com.carlostamayo.clasealvolante.ui.alumnos.CabeceraAlumno
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h1100dp-xxhdpi")
class AlumnoCapturasTest {

    @Test
    fun filtro() = capturar("alumnos_filtro") {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            com.carlostamayo.clasealvolante.ui.alumnos.FiltroTipo.entries.forEach { f ->
                com.carlostamayo.clasealvolante.ui.alumnos.SelectorFiltroAlumnos(filtro = f, onFiltro = {})
            }
        }
    }

    @Test
    fun cabecera() = capturar("alumno_cabecera") {
        Box(Modifier.padding(16.dp)) {
            CabeceraAlumno(
                alumno = Muestras.ana.copy(
                    categoriaMoto = "A2", clasesAsignadasMoto = 8,
                    notas = "Prefiere clases temprano. Le da miedo la calle 80.",
                    createdAt = 1_741_000_000_000
                ),
                conteo = ConteoClases(carro = 13, moto = 8),
                totalPagado = 850_000
            )
        }
    }
}
