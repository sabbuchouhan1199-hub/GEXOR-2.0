package com.gexor.runtime.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ink = Color(0xFF151515)
private val white = Color.White
private val gray = Color(0xFF565656)
private val silver = Color(0xFFBDBDBD)
private val night = Color(0xFF101010)
private val panel = Color(0xFF202020)
private val paper = Color(0xFFFAFAFA)
private val frost = Color(0xFFF5F5F5)

private val light = lightColorScheme(
    primary = ink, onPrimary = white, secondary = gray, background = paper,
    onBackground = ink, surface = white, onSurface = ink, onSurfaceVariant = gray,
    surfaceVariant = frost, outline = gray, outlineVariant = Color(0xFFDDDDDD),
    surfaceContainerHigh = white, surfaceContainerLow = white, surfaceTint = ink,
    secondaryContainer = frost, onSecondaryContainer = ink
)
private val dark = darkColorScheme(
    primary = frost, onPrimary = ink, secondary = silver, background = night,
    onBackground = frost, surface = panel, onSurface = frost, onSurfaceVariant = silver,
    surfaceVariant = panel, outline = silver, outlineVariant = Color(0xFF444444),
    surfaceContainerHigh = panel, surfaceContainerLow = panel, surfaceTint = frost,
    secondaryContainer = Color(0xFF383838), onSecondaryContainer = frost
)

@Composable
fun GexorTheme(isDark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDark) dark else light, content = content)
}
