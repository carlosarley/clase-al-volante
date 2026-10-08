package com.carlostamayo.clasealvolante.ui

import com.carlostamayo.clasealvolante.ui.onboarding.OnboardingScreen
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.carlostamayo.clasealvolante.ui.onboarding.paginasOnboarding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Cada página de la bienvenida, en tamaño de celular, en claro y oscuro. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w400dp-h840dp-xxhdpi")
class OnboardingCapturasTest {

    @Test
    fun paginas() {
        for (pagina in paginasOnboarding.indices) {
            for (oscuro in listOf(false, true)) {
                val sufijo = if (oscuro) "oscuro" else "claro"
                captureRoboImage("build/outputs/roborazzi/bienvenida_${pagina + 1}_$sufijo.png") {
                    ClaseAlVolanteTheme(darkTheme = oscuro) {
                        OnboardingScreen(onTerminar = {}, paginaInicial = pagina)
                    }
                }
            }
        }
    }

    /** Celular angosto: los objetos de la escena no deben chocar con la mascota. */
    @Test
    @Config(qualifiers = "w340dp-h740dp-xxhdpi")
    fun paginas_angosto() {
        for (pagina in paginasOnboarding.indices) {
            captureRoboImage("build/outputs/roborazzi/bienvenida_angosto_${pagina + 1}.png") {
                ClaseAlVolanteTheme(darkTheme = false) {
                    OnboardingScreen(onTerminar = {}, paginaInicial = pagina)
                }
            }
        }
    }
}
