package com.nxtspot.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.datastore.preferences.core.stringPreferencesKey
import com.composables.icons.lucide.*
import java.io.IOException
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException

// Newest first, comma separated
val RECENT = stringPreferencesKey("recent")

fun addRecent(current: String, id: String) =
    (listOf(id) + current.split(",").filter { it.isNotEmpty() && it != id }).take(8).joinToString(",")

@Composable
fun RecentRow(places: List<Place>, title: String = "Recently viewed", inset: Dp = 20.dp, onOpen: (Place) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.padding(horizontal = inset), style = MaterialTheme.typography.headlineSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = inset)) {
            items(places) { p ->
                Column(Modifier.width(120.dp).clickable { onOpen(p) }) {
                    Photo(p, Modifier.size(120.dp, 96.dp).clip(RoundedCornerShape(20.dp)))
                    Text(p.name, Modifier.padding(top = 6.dp), maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private data class Badge(val name: String, val how: String, val icon: ImageVector, val earned: Boolean)

@Composable
fun BadgeRow() {
    val context = LocalContext.current
    var badges by remember { mutableStateOf<List<Badge>>(emptyList()) }

    LaunchedEffect(Unit) {
        val visited = context.savedStore.data.first()[VISITED].orEmpty()
        val me = context.authStore.data.first()[USER].orEmpty()
        var cities = emptyList<String>()
        var gems = 0
        var reviews = 0
        try {
            if (visited.isNotEmpty()) {
                val a = JSONArray(send(context, "/rest/v1/places?select=city,category&id=in.(${visited.joinToString(",")})"))
                cities = List(a.length()) { a.getJSONObject(it).optString("city") }
                gems = (0 until a.length()).count { sameCategory(a.getJSONObject(it).optString("category"), "Hidden gems") }
            }
            reviews = JSONArray(send(context, "/rest/v1/place_reviews?select=id&user_id=eq.$me")).length()
        } catch (_: IOException) {
        } catch (_: JSONException) {
        }
        badges = listOf(
            Badge("First step", "Visit 1 place", Lucide.MapPin, visited.isNotEmpty()),
            Badge("Ten spots", "Visit 10 places", Lucide.Trophy, visited.size >= 10),
            Badge("Gem finder", "Visit a hidden gem", Lucide.Gem, gems > 0),
            Badge("Reviewer", "Write 3 reviews", Lucide.Star, reviews >= 3),
        ) + com.nxtspot.app.cities.map { city ->
            Badge("$city explorer", "Visit 5 in $city", Lucide.Landmark, cities.count { it == city } >= 5)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Badges", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            badges.forEach { b ->
                Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(Modifier.size(64.dp), shape = CircleShape, color = if (b.earned) Ink else Lavender,
                        contentColor = if (b.earned) Glow else Muted) {
                        Box(contentAlignment = Alignment.Center) { Icon(if (b.earned) b.icon else Lucide.Lock, null) }
                    }
                    Text(b.name, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    Text(if (b.earned) "Earned" else b.how, textAlign = TextAlign.Center, color = Muted,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
