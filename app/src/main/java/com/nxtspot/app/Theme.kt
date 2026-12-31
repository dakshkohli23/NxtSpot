package com.nxtspot.app

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

var darkMode by mutableStateOf(false)
val THEME = stringPreferencesKey("theme")

val Ivory: Color get() = if (darkMode) Color(0xFF101318) else Color(0xFFF8F7F3)
val Lavender: Color get() = if (darkMode) Color(0xFF262438) else Color(0xFFEAE8F5)
val Ink: Color get() = if (darkMode) Color(0xFFF1F0EC) else Color(0xFF242323)
val Muted: Color get() = if (darkMode) Color(0xFFA9A6B0) else Color(0xFF6D6A70)
val Card: Color get() = if (darkMode) Color(0xFF1C2029) else Color.White
val OnInk: Color get() = if (darkMode) Color(0xFF101318) else Color.White
val PastelInk = Color(0xFF242323) // text on pastel tiles in both themes
val Accent = Color(0xFF6C68A8)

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
fun NxtTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val mode by remember { context.savedStore.data.map { it[THEME] ?: "system" } }.collectAsState("system")
    val dark = if (mode == "system") isSystemInDarkTheme() else mode == "dark"
    SideEffect {
        darkMode = dark
        val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
        (context as? ComponentActivity)?.enableEdgeToEdge(bars, bars)
    }
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
    colorScheme = scheme.copy(
        primary = Ink, onPrimary = OnInk,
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
}

@Composable
fun ThemeChoice() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode by remember { context.savedStore.data.map { it[THEME] ?: "system" } }.collectAsState("system")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Theme", Modifier.weight(1f))
        listOf("system" to "Auto", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
            FilterChip(mode == key, { scope.launch { context.savedStore.edit { it[THEME] = key } } }, { Text(label) })
        }
    }
}
