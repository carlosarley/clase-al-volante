package com.carlostamayo.clasealvolante.ui

import androidx.test.core.app.ApplicationProvider
import com.carlostamayo.clasealvolante.data.local.entity.AlumnoEntity
import com.carlostamayo.clasealvolante.data.local.entity.TipoVehiculo
import com.carlostamayo.clasealvolante.data.preferencias.PreferenciasContacto
import com.carlostamayo.clasealvolante.domain.avisos.DiaHueco
import com.carlostamayo.clasealvolante.domain.avisos.EnlacesGrupos
import com.carlostamayo.clasealvolante.domain.avisos.HuecoLibre
import com.carlostamayo.clasealvolante.ui.avisos.HuecoLibreScreen
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

/** "Me quedó un horario libre": a 340dp, donde se cortan los textos. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w340dp-h1100dp-xxhdpi")
class HuecoLibreCapturasTest {

    private val alumnos = listOf(
        AlumnoEntity(id = 1, nombre = "Ana María Pérez", telefono = "3001234567", direccion = "", profesion = "", categoriaCarro = "B1"),
        AlumnoEntity(id = 2, nombre = "Juan Esteban Restrepo Gómez", telefono = "3109876543", direccion = "", profesion = "", categoriaCarro = "B1", categoriaMoto = "A2"),
        AlumnoEntity(id = 3, nombre = "Mario Moto", telefono = "3201112233", direccion = "", profesion = "", categoriaMoto = "A2")
    )

    @androidx.compose.runtime.Composable
    private fun pantalla(hueco: HuecoLibre?) {
        HuecoLibreScreen(
            alumnosActivos = flowOf(alumnos),
            prefsContacto = PreferenciasContacto(ApplicationProvider.getApplicationContext()),
            enlaces = EnlacesGrupos(carro = "https://chat.whatsapp.com/ABC"),
            onVolver = {},
            huecoInicial = hueco
        )
    }

    @Test
    fun sin_horario() = capturar("hueco_libre_vacio") { pantalla(null) }

    @Test
    fun con_horario() = capturar("hueco_libre_listo") {
        pantalla(HuecoLibre(TipoVehiculo.CARRO, DiaHueco.HOY, LocalTime.of(8, 30), LocalTime.of(11, 30)))
    }

    @Test
    fun invitar_grupos() = capturar("invitar_grupos") {
        com.carlostamayo.clasealvolante.ui.avisos.InvitarGruposScreen(
            alumnosActivos = flowOf(alumnos),
            prefsContacto = PreferenciasContacto(ApplicationProvider.getApplicationContext()),
            enlaces = EnlacesGrupos("https://chat.whatsapp.com/A", "https://chat.whatsapp.com/B", "https://chat.whatsapp.com/C"),
            onVolver = {}
        )
    }

    @Test
    fun seccion_grupos() = capturar("seccion_grupos") {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) {
            com.carlostamayo.clasealvolante.ui.paywall.SeccionGrupos(
                com.carlostamayo.clasealvolante.data.preferencias.PreferenciasGrupos(ApplicationProvider.getApplicationContext())
            )
        }
    }
}
