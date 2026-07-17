package com.raja.babytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Warm "nursery at dusk" palette — soft apricot + sage, easy on tired eyes.
private val Apricot = Color(0xFFE8956D)
private val ApricotDeep = Color(0xFFB35C33)
private val Sage = Color(0xFF7FA383)
private val Cream = Color(0xFFFDF6EF)
private val CreamCard = Color(0xFFF6E9DC)
private val Ink = Color(0xFF3A2E26)

private val NightBg = Color(0xFF1E1A17)
private val NightCard = Color(0xFF2B2521)
private val NightApricot = Color(0xFFEFA97F)
private val NightSage = Color(0xFF9CBCA0)
private val NightText = Color(0xFFEDE3D9)

private val LightScheme = lightColorScheme(
    primary = ApricotDeep,
    onPrimary = Color.White,
    primaryContainer = Apricot,
    onPrimaryContainer = Ink,
    secondary = Sage,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8DD),
    onSecondaryContainer = Ink,
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = CreamCard,
    onSurfaceVariant = Color(0xFF6B5D52)
)

private val DarkScheme = darkColorScheme(
    primary = NightApricot,
    onPrimary = Color(0xFF3A2113),
    primaryContainer = Color(0xFF5C3A26),
    onPrimaryContainer = NightText,
    secondary = NightSage,
    onSecondary = Color(0xFF20301F),
    secondaryContainer = Color(0xFF37453A),
    onSecondaryContainer = NightText,
    background = NightBg,
    onBackground = NightText,
    surface = NightBg,
    onSurface = NightText,
    surfaceVariant = NightCard,
    onSurfaceVariant = Color(0xFFBBA995)
)

@Composable
fun BabyTrackerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        content = content
    )
}
