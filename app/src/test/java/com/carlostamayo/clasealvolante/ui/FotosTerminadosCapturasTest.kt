package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.alumnos.TarjetaFotosTerminados
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Aviso de liberar espacio en Terminados, a 340dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w340dp-h600dp-xxhdpi")
class FotosTerminadosCapturasTest {

    @Test
    fun liberar_espacio() = capturar("terminados_liberar_fotos") {
        TarjetaFotosTerminados(
            total = 24,
            respaldadas = 20,
            onBorrar = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
