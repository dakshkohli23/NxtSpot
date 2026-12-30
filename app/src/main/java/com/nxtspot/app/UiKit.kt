package com.nxtspot.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*

val Night = Color(0xFF0D1522)
val Glow = Color(0xFF3DFCB0)

// The dark, mint-titled header used across screens
@Composable
fun DarkHeader(title: String, subtitle: String, onBack: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth()
        .background(Night, RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
        .statusBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onBack != null) IconButton(onBack) { Icon(Lucide.ArrowLeft, "Back", tint = Color.White) }
        Text(title, color = Glow, style = MaterialTheme.typography.displaySmall)
        Text(subtitle, color = Color(0xCCFFFFFF))
    }
}

@Composable
fun EmptyState(icon: ImageVector, text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(Modifier.size(88.dp), shape = CircleShape, color = Lavender) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(36.dp)) }
        }
        Text(text, color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable
fun ActionCircle(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(onClick, Modifier.size(60.dp), shape = CircleShape, color = if (active) Ink else Color.White,
            contentColor = if (active) Color.White else Ink, shadowElevation = 3.dp) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label) }
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
