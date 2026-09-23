package com.carlostamayo.clasealvolante.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme
import com.github.takahirom.roborazzi.captureRoboImage

/**
 * Dibuja [contenido] con el tema de la app, en claro y en oscuro, y guarda las
 * dos imágenes en `app/build/outputs/roborazzi/<nombre>_{claro,oscuro}.png`.
 *
 * Solo escribe archivos al correr `./gradlew recordRoborazziDebug`; con
 * `testDebugUnitTest` normal se ejecuta el dibujo (así se detecta si algo
 * revienta) pero no se guarda nada.
 */
fun capturar(nombre: String, contenido: @Composable () -> Unit) {
    for (oscuro in listOf(false, true)) {
        val sufijo = if (oscuro) "oscuro" else "claro"
        captureRoboImage("build/outputs/roborazzi/${nombre}_$sufijo.png") {
            ClaseAlVolanteTheme(darkTheme = oscuro) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.background
                ) { contenido() }
            }
        }
    }
}
