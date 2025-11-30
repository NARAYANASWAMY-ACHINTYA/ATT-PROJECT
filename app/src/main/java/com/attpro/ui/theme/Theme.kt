package com.attpro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightPalette = lightColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    secondary = Malibu,
    tertiary = Mint,
    background = Color(0xFFF5F5F9),
    surface = Color(0xFFFBFBFF),
    onSurface = Color(0xFF0F172A)
)

private val DarkPalette = darkColorScheme(
    primary = ElectricViolet,
    secondary = Malibu,
    tertiary = Mint,
    background = Midnight,
    surface = Midnight,
    onSurface = Color(0xFFE2E8F0)
)

@Composable
fun AttproTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkPalette else LightPalette,
        typography = AppTypography,
        content = content
    )
}

