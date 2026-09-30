package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.theme.IconosPestanas
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h300dp-xxhdpi")
class BarraPestanasCapturasTest {

    @Test
    fun barra() = capturar("barra_pestanas") {
        // Margen arriba para que se vean las esquinas redondeadas y la sombra.
        Box(Modifier.padding(top = 32.dp)) {
            BarraPestanas(
                pestanas = listOf(
                    Pestana("home", "Inicio", IconosPestanas.Inicio, IconosPestanas.InicioActivo),
                    Pestana("calendario", "Calendario", IconosPestanas.Calendario, IconosPestanas.CalendarioActivo),
                    Pestana("alumnos", "Alumnos", IconosPestanas.Alumnos, IconosPestanas.AlumnosActivo),
                    Pestana("pagos", "Pagos", IconosPestanas.Pagos, IconosPestanas.PagosActivo),
                    Pestana("cuenta", "Cuenta", IconosPestanas.Cuenta, IconosPestanas.CuentaActivo)
                ),
                seleccionada = { it == "home" },
                onPestana = {},
                icono = { p, activa -> IconoPestanaSimple(p, activa) }
            )
        }
    }
}
