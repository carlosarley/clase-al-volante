package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.carlostamayo.clasealvolante.ui.common.FondoCabecera
import com.carlostamayo.clasealvolante.ui.common.TemaCabecera
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** El fondo con siluetas de cada pestaña, uno debajo del otro. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h1100dp-xxhdpi")
class CabecerasCapturasTest {

    @Test
    fun como_usar() = capturar("como_usar") {
        com.carlostamayo.clasealvolante.ui.ayuda.ComoUsarScreen(onVolver = {}, onVerRecorrido = {})
    }

    @Test
    fun todas() = capturar("cabeceras") {
        Column {
            TemaCabecera.entries.forEach { tema ->
                Box {
                    FondoCabecera(tema = tema, alto = 210.dp)
                    Text(
                        tema.name.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(start = 16.dp, top = 24.dp)
                    )
                }
            }
        }
    }
}
