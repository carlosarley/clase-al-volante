package com.carlostamayo.clasealvolante.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Paleta tonal a partir del azul del logo (#1565C0). Secundario verde azulado
 * (lo que antes era el "teal" de la app) y terciario violeta para énfasis.
 */

internal val EsquemaClaro = lightColorScheme(
    primary = Color(0xFF1560BD),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    inversePrimary = Color(0xFFA8C8FF),
    secondary = Color(0xFF006A60),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF9EF2E3),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFF6F5675),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF9D8FD),
    onTertiaryContainer = Color(0xFF28132E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF43474E),
    surfaceTint = Color(0xFF1560BD),
    inverseSurface = Color(0xFF2E3036),
    inverseOnSurface = Color(0xFFEFF0F7),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF8F9FF),
    surfaceDim = Color(0xFFD8DAE0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3FA),
    surfaceContainer = Color(0xFFECEEF4),
    surfaceContainerHigh = Color(0xFFE6E8EE),
    surfaceContainerHighest = Color(0xFFE1E2E8)
)

internal val EsquemaOscuro = darkColorScheme(
    primary = Color(0xFFA8C8FF),
    onPrimary = Color(0xFF003064),
    primaryContainer = Color(0xFF00468C),
    onPrimaryContainer = Color(0xFFD6E3FF),
    inversePrimary = Color(0xFF1560BD),
    secondary = Color(0xFF82D5C7),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005048),
    onSecondaryContainer = Color(0xFF9EF2E3),
    tertiary = Color(0xFFDCBCE0),
    onTertiary = Color(0xFF3F2844),
    tertiaryContainer = Color(0xFF563E5C),
    onTertiaryContainer = Color(0xFFF9D8FD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE1E2E8),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE1E2E8),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceTint = Color(0xFFA8C8FF),
    inverseSurface = Color(0xFFE1E2E8),
    inverseOnSurface = Color(0xFF2E3036),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF43474E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF37393E),
    surfaceDim = Color(0xFF111318),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A)
)

/**
 * Colores con significado propio de la app. Cada uno viene con su "on" (texto
 * encima) y su versión suave de fondo, igual que los de Material.
 */
@Immutable
data class ColoresApp(
    val exito: Color,
    val onExito: Color,
    val exitoContainer: Color,
    val onExitoContainer: Color,
    val aviso: Color,
    val onAviso: Color,
    val avisoContainer: Color,
    val onAvisoContainer: Color,
    /** Clases de carro: bloques del calendario, chips, barras. */
    val carro: Color,
    val carroContainer: Color,
    val onCarroContainer: Color,
    /** Clases de moto. */
    val moto: Color,
    val motoContainer: Color,
    val onMotoContainer: Color
)

internal val ColoresAppClaro = ColoresApp(
    exito = Color(0xFF1B6D2F),
    onExito = Color(0xFFFFFFFF),
    exitoContainer = Color(0xFFA3F5A8),
    onExitoContainer = Color(0xFF002107),
    aviso = Color(0xFF8A5100),
    onAviso = Color(0xFFFFFFFF),
    avisoContainer = Color(0xFFFFDCBE),
    onAvisoContainer = Color(0xFF2C1600),
    carro = Color(0xFF1560BD),
    carroContainer = Color(0xFFD6E3FF),
    onCarroContainer = Color(0xFF001B3E),
    moto = Color(0xFF006A60),
    motoContainer = Color(0xFF9EF2E3),
    onMotoContainer = Color(0xFF00201C)
)

internal val ColoresAppOscuro = ColoresApp(
    exito = Color(0xFF88D98E),
    onExito = Color(0xFF003911),
    exitoContainer = Color(0xFF00531B),
    onExitoContainer = Color(0xFFA3F5A8),
    aviso = Color(0xFFFFB871),
    onAviso = Color(0xFF4A2800),
    avisoContainer = Color(0xFF693C00),
    onAvisoContainer = Color(0xFFFFDCBE),
    carro = Color(0xFFA8C8FF),
    carroContainer = Color(0xFF00468C),
    onCarroContainer = Color(0xFFD6E3FF),
    moto = Color(0xFF82D5C7),
    motoContainer = Color(0xFF005048),
    onMotoContainer = Color(0xFF9EF2E3)
)

internal val LocalColoresApp = staticCompositionLocalOf { ColoresAppClaro }
