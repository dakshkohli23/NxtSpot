package com.nxtspot.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*

data class Category(val name: String, val icon: ImageVector, val tint: Long)

val categories by lazy {
    listOf(
        Category("Malls", Lucide.ShoppingBag, 0xFFFCE4EC), Category("Food", Lucide.Utensils, 0xFFFFF0DB),
        Category("Cafés", Lucide.Coffee, 0xFFEFE5DC), Category("Street food", Lucide.Pizza, 0xFFFFE7D6),
        Category("Gaming", Lucide.Gamepad2, 0xFFE7E5FB), Category("Parks", Lucide.TreePine, 0xFFE1F3E3),
        Category("Cinemas", Lucide.Film, 0xFFE3EEF9), Category("Markets", Lucide.Store, 0xFFFDF3CF),
        Category("Temples", Lucide.Bell, 0xFFFFEBD2), Category("Gurudwaras", Lucide.Sun, 0xFFFFF4C7),
        Category("Mosques", Lucide.Moon, 0xFFDFF1EE), Category("Churches", Lucide.Church, 0xFFE8EAF6),
        Category("Heritage", Lucide.Landmark, 0xFFF1E8DA), Category("Hidden gems", Lucide.Gem, 0xFFDDF4F8),
        Category("Nightlife", Lucide.Music, 0xFFF3E1F7), Category("Fitness", Lucide.Dumbbell, 0xFFE6F0D5),
    )
}

// "Cafe", "Cafés" and "cafes" all count as the same category
fun sameCategory(a: String, b: String): Boolean {
    fun n(s: String) = s.trim().lowercase().replace('é', 'e').removeSuffix("s")
    return n(a) == n(b)
}

// Two rows, eight columns, swipe sideways
@Composable
fun CategoryGrid(selected: String, onPick: (String) -> Unit) {
    LazyHorizontalGrid(GridCells.Fixed(2), Modifier.fillMaxWidth().height(212.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(categories) { c ->
            val on = sameCategory(selected, c.name)
            val size by animateFloatAsState(if (on) 1.12f else 1f, label = "tile")
            Surface({ onPick(if (on) "" else c.name) }, Modifier.width(78.dp), color = Color.Transparent) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(Modifier.size(60.dp).scale(size), shape = RoundedCornerShape(18.dp),
                        color = if (on) Ink else Color(c.tint), contentColor = if (on) Color.White else Ink) {
                        Box(contentAlignment = Alignment.Center) { Icon(c.icon, null, Modifier.size(28.dp)) }
                    }
                    Text(c.name, Modifier.padding(top = 4.dp), maxLines = 2, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
