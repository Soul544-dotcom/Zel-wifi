package com.zelwifi.doctor.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0A0E1A)
val Emerald = Color(0xFF00E5A0)
val Purple = Color(0xFF7C4DFF)
val Gold = Color(0xFFFFD700)
val Danger = Color(0xFFFF5252)
val Warn = Color(0xFFFFC107)
val Txt = Color(0xFFE8ECF4)

@Composable
fun ZelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Emerald,
            secondary = Purple,
            background = Bg,
            surface = Color(0xFF121826),
            error = Danger,
            onBackground = Txt,
            onSurface = Txt
        ),
        content = content
    )
}
