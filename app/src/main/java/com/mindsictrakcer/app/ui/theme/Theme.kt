package com.mindsictrakcer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PrimaryGreen = Color(0xFF5E8B7E)
private val SoftBlue = Color(0xFFA7C7E7)
private val DarkSlate = Color(0xFF2F3E46)
private val LightGray = Color(0xFFF5F5F4)
private val DustyPink = Color(0xFFE8AEB3)

private val LightScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color.White,
    secondary = SoftBlue,
    onSecondary = DarkSlate,
    tertiary = DustyPink,
    background = LightGray,
    surface = Color.White,
    onSurface = DarkSlate,
    onBackground = DarkSlate,
    outline = Color(0xFFDCE3E0)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8DB9AA),
    secondary = Color(0xFFB8D5F0),
    tertiary = Color(0xFFF0BFC3),
    background = Color(0xFF18211F),
    surface = Color(0xFF24312E),
    onSurface = Color(0xFFE6EFEB),
    onBackground = Color(0xFFE6EFEB),
    outline = Color(0xFF44534F)
)

@Composable
fun MindsicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        typography = MaterialTheme.typography,
        content = content
    )
}
