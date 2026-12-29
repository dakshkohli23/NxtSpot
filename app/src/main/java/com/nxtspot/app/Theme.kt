package com.nxtspot.app

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

val Ivory = Color(0xFFF8F7F3)
val Lavender = Color(0xFFEAE8F5)
val Ink = Color(0xFF242323)
val Muted = Color(0xFF6D6A70)

private val serif = TextStyle(fontFamily = FontFamily.Serif)

@Composable
fun NxtTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(
        primary = Ink, onPrimary = Color.White,
        background = Ivory, onBackground = Ink,
        surface = Ivory, onSurface = Ink, onSurfaceVariant = Muted,
        secondaryContainer = Lavender, onSecondaryContainer = Ink,
    ),
    typography = Typography(
        displaySmall = serif.copy(fontSize = 38.sp, lineHeight = 44.sp),
        headlineSmall = serif.copy(fontSize = 24.sp, lineHeight = 30.sp),
    ),
    content = content,
)
