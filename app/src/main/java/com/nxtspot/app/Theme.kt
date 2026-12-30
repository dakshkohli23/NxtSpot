package com.nxtspot.app

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

val Ivory = Color(0xFFF8F7F3)
val Accent = Color(0xFF6C68A8)
val Lavender = Color(0xFFEAE8F5)
val Ink = Color(0xFF242323)
val Muted = Color(0xFF6D6A70)

private val Nunito = FontFamily(
    Font(R.font.nunito_400, FontWeight.Normal),
    Font(R.font.nunito_600, FontWeight.Medium),
    Font(R.font.nunito_600, FontWeight.SemiBold),
    Font(R.font.nunito_800, FontWeight.Bold),
    Font(R.font.nunito_800, FontWeight.ExtraBold),
)
private val serif = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold)
private fun nunito(t: Typography) = t.copy(
    titleMedium = t.titleMedium.copy(fontFamily = Nunito), bodyLarge = t.bodyLarge.copy(fontFamily = Nunito),
    bodyMedium = t.bodyMedium.copy(fontFamily = Nunito), bodySmall = t.bodySmall.copy(fontFamily = Nunito),
    labelLarge = t.labelLarge.copy(fontFamily = Nunito), labelMedium = t.labelMedium.copy(fontFamily = Nunito),
)

@Composable
fun NxtTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(
        primary = Ink, onPrimary = Color.White,
        background = Ivory, onBackground = Ink,
        surface = Ivory, onSurface = Ink, onSurfaceVariant = Muted,
        secondaryContainer = Lavender, onSecondaryContainer = Ink,
    ),
    shapes = androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    ),
    typography = nunito(Typography(
        displaySmall = serif.copy(fontSize = 38.sp, lineHeight = 44.sp),
        headlineSmall = serif.copy(fontSize = 24.sp, lineHeight = 30.sp),
    )),
    content = content,
)
