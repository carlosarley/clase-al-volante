package com.carlostamayo.clasealvolante.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Paleta tonal a partir del azul vivo del logo (#2176F3). El primario baja a
 * #1767E0 para que el texto blanco encima se lea bien. Secundario verde
 * azulado (lo que antes era el "teal" de la app) y terciario violeta, que
 * marca lo nuevo (inscripciones).
 *
 * Las superficies (tarjetas, menús, cajas) llevan un toque menta, el mismo
 * verde de las clases de moto muy suavizado, en vez del gris de Material:
 * combina con el azul y los chips azules se siguen destacando encima.
 */

internal val EsquemaClaro = lightColorScheme(
    primary = Color(0xFF1767E0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E4FF),
    onPrimaryContainer = Color(0xFF001A45),
    inversePrimary = Color(0xFFADC6FF),
    secondary = Color(0xFF006A60),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF9EF2E3),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFF6A4FC8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE8DEFF),
    onTertiaryContainer = Color(0xFF21005E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFD3E8E3),
    onSurfaceVariant = Color(0xFF43474E),
    surfaceTint = Color(0xFF1767E0),
    inverseSurface = Color(0xFF2E3036),
    inverseOnSurface = Color(0xFFEFF0F7),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF8F9FF),
    surfaceDim = Color(0xFFD8DAE0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF9F7),
    surfaceContainer = Color(0xFFE7F6F3),
    surfaceContainerHigh = Color(0xFFDFF2EE),
    surfaceContainerHighest = Color(0xFFD5EEE8)
)

/*
 * En oscuro los contenedores van más apagados que los tonos estándar de
 * Material (azul marino en vez de azul vivo, violeta y rojo sordos): sobre el
 * fondo casi negro los saturados encandilan y no combinan entre sí.
 */
internal val EsquemaOscuro = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002E6C),
    primaryContainer = Color(0xFF1E3F7A),
    onPrimaryContainer = Color(0xFFD8E4FF),
    inversePrimary = Color(0xFF1767E0),
    secondary = Color(0xFF82D5C7),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005048),
    onSecondaryContainer = Color(0xFF9EF2E3),
    tertiary = Color(0xFFCDBDFF),
    onTertiary = Color(0xFF381E8C),
    tertiaryContainer = Color(0xFF3F3572),
    onTertiaryContainer = Color(0xFFE8DEFF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF6E2A28),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE1E2E8),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE1E2E8),
    surfaceVariant = Color(0xFF3A4A47),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceTint = Color(0xFFADC6FF),
    inverseSurface = Color(0xFFE1E2E8),
    inverseOnSurface = Color(0xFF2E3036),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF43474E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF37393E),
    surfaceDim = Color(0xFF111318),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF16201F),
    surfaceContainer = Color(0xFF1A2524),
    surfaceContainerHigh = Color(0xFF232F2E),
    surfaceContainerHighest = Color(0xFF2C3938)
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
    val onMotoContainer: Color,
    /**
     * Degradados de los heroes (Vehículos, tarjeta de perfil, selectores),
     * de arriba-izquierda a abajo-derecha. El texto encima va en blanco; en
     * oscuro son más profundos para no encandilar sobre el fondo negro.
     */
    val heroCarro: List<Color> = listOf(Color(0xFF2176F3), Color(0xFF0A40A0)),
    val heroMoto: List<Color> = listOf(Color(0xFF12A594), Color(0xFF004D45))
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
    carro = Color(0xFF1767E0),
    carroContainer = Color(0xFFD8E4FF),
    onCarroContainer = Color(0xFF001A45),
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
    avisoContainer = Color(0xFF5E3A12),
    onAvisoContainer = Color(0xFFFFDCBE),
    carro = Color(0xFFADC6FF),
    carroContainer = Color(0xFF1E3F7A),
    onCarroContainer = Color(0xFFD8E4FF),
    moto = Color(0xFF82D5C7),
    motoContainer = Color(0xFF005048),
    onMotoContainer = Color(0xFF9EF2E3),
    heroCarro = listOf(Color(0xFF1D5BC4), Color(0xFF0B2E6E)),
    heroMoto = listOf(Color(0xFF0E8174), Color(0xFF003A34))
)

internal val LocalColoresApp = staticCompositionLocalOf { ColoresAppClaro }
