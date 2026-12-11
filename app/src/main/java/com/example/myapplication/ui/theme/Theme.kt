package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// The app only has a light theme
private val LightColorScheme = lightColorScheme(
    primary = Navy,
    secondary = LightBlue,
    tertiary = LightBlue
)

@Composable
fun MyApplicationTheme(content: @Composable () -> Unit) {
    val colorScheme = LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}