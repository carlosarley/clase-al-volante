package com.carlostamayo.clasealvolante.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Tema de la app: paleta azul de la marca (el del logo), tipografía Plus
 * Jakarta Sans y esquinas redondeadas. Además de los colores de Material,
 * expone [coloresApp] con los colores de estado (éxito, aviso, peligro) y los
 * de carro/moto, para que ninguna pantalla escriba un `Color(0x…)` a mano.
 */
@Composable
fun ClaseAlVolanteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalColoresApp provides if (darkTheme) ColoresAppOscuro else ColoresAppClaro
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) EsquemaOscuro else EsquemaClaro,
            typography = Tipografia,
            shapes = Formas,
            content = content
        )
    }
}

/** Modo del tema que se está viendo y cómo cambiarlo (botón de Inicio). */
class ModoTema(val oscuro: Boolean, val alternar: () -> Unit)

/** Null fuera de la actividad (capturas, vistas previas): ahí no hay botón. */
val LocalModoTema = staticCompositionLocalOf<ModoTema?> { null }

/** Colores de estado y de tipo de vehículo del tema activo. */
val MaterialTheme.coloresApp: ColoresApp
    @Composable
    @ReadOnlyComposable
    get() = LocalColoresApp.current
