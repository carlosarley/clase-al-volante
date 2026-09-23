package com.carlostamayo.clasealvolante.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlostamayo.clasealvolante.R

/** Plus Jakarta Sans (OFL), empaquetada para que se vea igual sin internet. */
internal val Jakarta = FontFamily(
    Font(R.font.jakarta_400, FontWeight.Normal),
    Font(R.font.jakarta_500, FontWeight.Medium),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold),
    Font(R.font.jakarta_800, FontWeight.ExtraBold)
)

private val base = Typography()

private fun TextStyle.jakarta(peso: FontWeight? = null) =
    copy(fontFamily = Jakarta, fontWeight = peso ?: fontWeight)

/**
 * La escala de Material con la fuente de la marca. Los títulos van un punto
 * más pesados: la app se lee de pie, al sol y con prisa.
 */
internal val Tipografia = Typography(
    displayLarge = base.displayLarge.jakarta(FontWeight.Bold),
    displayMedium = base.displayMedium.jakarta(FontWeight.Bold),
    displaySmall = base.displaySmall.jakarta(FontWeight.Bold),
    headlineLarge = base.headlineLarge.jakarta(FontWeight.Bold),
    headlineMedium = base.headlineMedium.jakarta(FontWeight.Bold),
    headlineSmall = base.headlineSmall.jakarta(FontWeight.Bold),
    titleLarge = base.titleLarge.jakarta(FontWeight.Bold),
    titleMedium = base.titleMedium.jakarta(FontWeight.SemiBold),
    titleSmall = base.titleSmall.jakarta(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.jakarta(),
    bodyMedium = base.bodyMedium.jakarta(),
    bodySmall = base.bodySmall.jakarta(),
    labelLarge = base.labelLarge.jakarta(FontWeight.SemiBold),
    labelMedium = base.labelMedium.jakarta(FontWeight.SemiBold),
    labelSmall = base.labelSmall.jakarta(FontWeight.Medium).copy(letterSpacing = 0.3.sp)
)

internal val Formas = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
