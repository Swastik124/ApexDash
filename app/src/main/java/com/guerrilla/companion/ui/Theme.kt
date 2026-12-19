package com.guerrilla.companion.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Graphite = Color(0xFF16181B)
val Silver = Color(0xFFB8BCC2)
val ACCENTS = listOf(0xFFD32F2F, 0xFFFF6D00, 0xFF1E88E5, 0xFF00C853, 0xFFB8BCC2).map { it.toInt() }

@Composable
fun GuerrillaTheme(mode: Int, accent: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    val a = Color(accent)
    val scheme = if (dark) darkColorScheme(
        primary = a, background = Color(0xFF0B0B0C), surface = Graphite,
        surfaceVariant = Color(0xFF1F2226), onSurface = Color(0xFFECEEF0), onSurfaceVariant = Silver
    ) else lightColorScheme(
        primary = a, background = Color(0xFFF4F5F6), surface = Color.White,
        surfaceVariant = Color(0xFFE6E8EB)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
