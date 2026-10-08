package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.home.SaludoDelDia
import com.carlostamayo.clasealvolante.ui.home.mensajePicoYPlaca
import com.carlostamayo.clasealvolante.ui.home.TarjetaAvisoVehiculo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h900dp-xxhdpi")
class AvisoVehiculoCapturasTest {

    @Test
    fun aviso_y_franja() = capturar("aviso_vehiculo") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            SaludoDelDia(
                saludo = "Buenos días",
                nombre = "Carlos Tamayo",
                hoy = java.time.LocalDate.of(2026, 9, 23),
                mensaje = mensajePicoYPlaca(setOf(6, 7, 8, 9, 0), null, emptyList(), sinVehiculos = true, totalVehiculos = 0, ciudad = "Bogotá")
            )
            TarjetaAvisoVehiculo(onAgregar = {}, onAhoraNo = {})
        }
    }
}
