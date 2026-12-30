package com.nxtspot.app

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*

// One section for events and offers, with a switch between them
@Composable
fun WhatsOn(events: List<Event>, offers: List<Offer>, city: String, admin: Boolean, onChanged: () -> Unit) {
    var picked by remember(city) { mutableStateOf(0) }
    val tab = if (events.isEmpty()) 1 else if (offers.isEmpty()) 0 else picked
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("What's on", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            Surface(shape = CircleShape, color = Color.White) {
                Row(Modifier.padding(4.dp)) {
                    listOf("Events" to events.size, "Offers" to offers.size).forEachIndexed { i, (label, count) ->
                        if (count > 0) Surface({ picked = i }, shape = CircleShape, color = if (tab == i) Ink else Color.White,
                            contentColor = if (tab == i) Color.White else Ink) {
                            Text("$label $count", Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        if (tab == 0) EventRow(events, city, admin, onChanged) else OfferRow(offers, admin, onChanged)
    }
}

private data class Mood(val name: String, val icon: ImageVector, val from: Long, val to: Long, val categories: List<String>)

private val moods by lazy {
    listOf(
        Mood("Peaceful", Lucide.TreePine, 0xFF1F6F5B, 0xFF0F3B33, listOf("Parks", "Temples", "Gurudwaras", "Heritage", "Hidden gems")),
        Mood("Romantic", Lucide.Heart, 0xFFC2506B, 0xFF6E2A45, listOf("Cafés", "Parks", "Hidden gems")),
        Mood("With friends", Lucide.Gamepad2, 0xFF5B54B8, 0xFF2C285C, listOf("Gaming", "Cafés", "Food", "Street food", "Nightlife")),
        Mood("Spiritual", Lucide.Sun, 0xFFD58A2A, 0xFF7A4612, listOf("Temples", "Gurudwaras", "Mosques", "Churches")),
        Mood("Family day", Lucide.ShoppingBag, 0xFF2D6FA8, 0xFF163A5C, listOf("Parks", "Malls", "Cinemas", "Food")),
        Mood("Low budget", Lucide.Tag, 0xFF5E6B2E, 0xFF303716, emptyList()),
    )
}

// Moods are picked by category, and "Low budget" by cost
fun matchesMood(p: Place, name: String): Boolean {
    val mood = moods.firstOrNull { it.name == name } ?: return true
    return if (mood.categories.isEmpty()) p.budget != null && p.budget <= 300
    else mood.categories.any { sameCategory(it, p.category) }
}

@Composable
fun MoodRow(places: List<Place>, selected: String, onPick: (String) -> Unit) {
    val shown = moods.map { m -> m to places.count { matchesMood(it, m.name) } }.filter { it.second > 0 }
    if (shown.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pick a mood", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
            items(shown) { (mood, count) ->
                val on = selected == mood.name
                Box(Modifier.size(136.dp, 176.dp).clip(RoundedCornerShape(if (on) 68.dp else 28.dp))
                    .background(Brush.verticalGradient(listOf(Color(mood.from), Color(mood.to))))
                    .clickable { onPick(if (on) "" else mood.name) }) {
                    Icon(mood.icon, null, Modifier.align(Alignment.TopCenter).padding(top = 30.dp).size(44.dp), Color.White)
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(mood.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(if (on) "Tap to clear" else "$count places", color = Color(0xCCFFFFFF), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
