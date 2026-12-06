package com.lexiflow.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LexiColors = lightColorScheme(
    primary = Color(0xFF2F4B9E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE3FF),
    onPrimaryContainer = Color(0xFF0B1F5C),
    secondaryContainer = Color(0xFFE3E7F5),
    onSecondaryContainer = Color(0xFF1B2140),
    tertiaryContainer = Color(0xFFFFE9C7),
    onTertiaryContainer = Color(0xFF4A3000),
    background = Color(0xFFFAFAFD),
    surface = Color(0xFFFAFAFD)
)

@Composable
fun LexiFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LexiColors, content = content)
}
