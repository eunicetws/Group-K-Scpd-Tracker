package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// The app only has a light theme
// Every colour comes from Color.kt, so pop-ups, text boxes and error text do not use Material's own colours
private val LightColorScheme = lightColorScheme(
    primary = Navy,
    secondary = LightBlue,
    tertiary = LightBlue,
    background = White,
    onBackground = Black,
    surface = White,
    onSurface = Black,
    // The background of pop-ups such as AlertDialog
    surfaceContainerHigh = White,
    error = Red,
    outline = Grey,
    outlineVariant = LightGrey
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