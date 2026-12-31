package com.mindsictrakcer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Day = lightColorScheme(
    primary = Color(0xFF19383D), onPrimary = Color.White,
    primaryContainer = Color(0xFFE1EFE9), onPrimaryContainer = Color(0xFF245F55),
    secondary = Color(0xFF245F55), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEFE6), onSecondaryContainer = Color(0xFF1B534A),
    tertiary = Color(0xFF366095), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4EFFB), onTertiaryContainer = Color(0xFF284D7D),
    error = Color(0xFFAA343B), onError = Color.White, errorContainer = Color(0xFFFFE8E6),
    onErrorContainer = Color(0xFF821E2E),
    background = Color(0xFFF4F7F4), onBackground = Color(0xFF172F35),
    surface = Color.White, onSurface = Color(0xFF172F35), surfaceTint = Color.Transparent,
    surfaceVariant = Color(0xFFEBF1ED), onSurfaceVariant = Color(0xFF4F6566),
    outline = Color(0xFF758883), outlineVariant = Color(0xFFDDE6E1),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF9FCFA), surfaceContainerHigh = Color(0xFFEEF5F1),
    surfaceContainerHighest = Color(0xFFE6F0EB), inverseSurface = Color(0xFF19383D),
    inverseOnSurface = Color.White, inversePrimary = Color(0xFFA7E2D1)
)
private val Night = darkColorScheme(
    primary = Color(0xFFA7E2D1), onPrimary = Color(0xFF103730),
    primaryContainer = Color(0xFF263D39), onPrimaryContainer = Color(0xFFB4E8D8),
    secondary = Color(0xFF96DACA), onSecondary = Color(0xFF103730),
    secondaryContainer = Color(0xFF29443C), onSecondaryContainer = Color(0xFFB9EFE0),
    tertiary = Color(0xFFA5C9FF), onTertiary = Color(0xFF142F51),
    tertiaryContainer = Color(0xFF223B54), onTertiaryContainer = Color(0xFFC3DEFF),
    error = Color(0xFFFFB4B2), onError = Color(0xFF541D25),
    errorContainer = Color(0xFF542732), onErrorContainer = Color(0xFFFFD7D7),
    background = Color(0xFF101B1C), onBackground = Color(0xFFEAF4F0),
    surface = Color(0xFF1B2B2B), onSurface = Color(0xFFEAF4F0), surfaceTint = Color.Transparent,
    surfaceVariant = Color(0xFF253838), onSurfaceVariant = Color(0xFFA8BFBB),
    outline = Color(0xFF829B95), outlineVariant = Color(0xFF334744),
    surfaceContainerLowest = Color(0xFF101B1C), surfaceContainerLow = Color(0xFF1B2B2B),
    surfaceContainer = Color(0xFF203333), surfaceContainerHigh = Color(0xFF263D39),
    surfaceContainerHighest = Color(0xFF304947), inverseSurface = Color(0xFFD7EFE8),
    inverseOnSurface = Color(0xFF19383D), inversePrimary = Color(0xFF245F55)
)

@Immutable
data class ToneSet(val rose: Color, val warning: Color, val positive: Color)
private val lightTones = ToneSet(Color(0xFF95516B), Color(0xFF845015), Color(0xFF286745))
private val darkTones = ToneSet(Color(0xFFF4AFC7), Color(0xFFFFCC83), Color(0xFF90DBAD))
val LocalTones = staticCompositionLocalOf { lightTones }

private fun type(size: Int, leading: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) =
    TextStyle(fontSize = size.sp, lineHeight = leading.sp, fontWeight = weight,
        fontFamily = FontFamily.SansSerif, letterSpacing = tracking.sp, fontFeatureSettings = "tnum")

private val Type = Typography(
    displaySmall = type(34,40,FontWeight.SemiBold,-1.0),
    headlineLarge = type(30,36,FontWeight.SemiBold,-0.8),
    headlineMedium = type(28,34,FontWeight.SemiBold,-0.6),
    headlineSmall = type(22,28,FontWeight.SemiBold,-0.4),
    titleLarge = type(20,26,FontWeight.SemiBold,-0.35),
    titleMedium = type(18,24,FontWeight.SemiBold,-0.25),
    titleSmall = type(16,22,FontWeight.Medium),
    bodyLarge = type(16,24), bodyMedium = type(14,20), bodySmall = type(12,17),
    labelLarge = type(14,20,FontWeight.SemiBold), labelMedium = type(13,18,FontWeight.Medium),
    labelSmall = type(12,17,FontWeight.Medium,0.1)
)
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MindsicTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalTones provides if (dark) darkTones else lightTones) {
        MaterialTheme(colorScheme = if (dark) Night else Day, typography = Type,
            shapes = AppShapes, content = content)
    }
}
