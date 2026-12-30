package com.nxtspot.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.*

private fun gap(a: Place, b: Place): Double? =
    if (a.lat != null && a.lng != null && b.lat != null && b.lng != null) distanceKm(a.lat, a.lng, b.lat, b.lng) else null

// Random first stop, then the nearest remaining one, preferring a different category.
// With a budget set, only places with a known cost that fits are used.
fun buildPlan(places: List<Place>, wanted: Set<String>, stops: Int, budget: Int): List<Place> {
    val pool = places.filter { p ->
        (wanted.isEmpty() || wanted.any { sameCategory(it, p.category) }) &&
            (budget == 0 || (p.budget != null && p.budget <= budget))
    }.shuffled().toMutableList()
    val plan = mutableListOf<Place>()
    var spent = 0
    while (plan.size < stops) {
        val affordable = pool.filter { budget == 0 || spent + (it.budget ?: 0) <= budget }
        if (affordable.isEmpty()) break
        val last = plan.lastOrNull()
        val next = if (last == null) affordable.first() else affordable.minByOrNull {
            (gap(last, it) ?: 50.0) + if (sameCategory(last.category, it.category)) 3.0 else 0.0
        }!!
        plan += next
        pool -= next
        spent += next.budget ?: 0
    }
    return plan
}

@Composable
fun OutingPlanner(city: String, places: List<Place>, onClose: () -> Unit) {
    val context = LocalContext.current
    var stops by remember { mutableIntStateOf(3) }
    var budget by remember { mutableIntStateOf(0) }
    var wanted by remember { mutableStateOf(setOf<String>()) }
    var plan by remember { mutableStateOf<List<Place>?>(null) }

    fun open(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app can open this", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DarkHeader("Plan an outing", "A route from places listed in $city.", onClose)
                Column(Modifier.padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("How long?", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2 to "Few hours", 3 to "Half day", 5 to "Full day").forEach { (n, label) ->
                            FilterChip(stops == n, { stops = n; plan = null }, { Text(label) }, shape = CircleShape)
                        }
                    }
                    Text("Total budget per person", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 500, 1000, 2000, 5000).forEach {
                            FilterChip(budget == it, { budget = it; plan = null },
                                { Text(if (it == 0) "Any" else "₹$it") }, shape = CircleShape)
                        }
                    }
                    Text("What do you like?", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.filter { c -> places.any { sameCategory(it.category, c.name) } }.forEach { c ->
                            FilterChip(c.name in wanted, {
                                wanted = if (c.name in wanted) wanted - c.name else wanted + c.name
                                plan = null
                            }, { Text(c.name) }, shape = CircleShape, leadingIcon = { Icon(c.icon, null, Modifier.size(16.dp)) })
                        }
                    }
                    Button({ plan = buildPlan(places, wanted, stops, budget) }, Modifier.fillMaxWidth().height(56.dp)) {
                        Text(if (plan == null) "Make my plan" else "Shuffle")
                    }
                    plan?.let { route ->
                        if (route.isEmpty()) EmptyState(Lucide.MapPin, "Nothing matches. Try another budget or category.")
                        else if (route.size < stops) Text("Only ${route.size} matching places found.", color = Muted)
                        route.forEachIndexed { i, p ->
                            if (i > 0) gap(route[i - 1], p)?.let { Text("↓  about ${formatKm(it)}", color = Muted) }
                            Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
                                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(Modifier.size(36.dp), shape = CircleShape, color = Ink, contentColor = Color.White) {
                                        Box(contentAlignment = Alignment.Center) { Text("${i + 1}") }
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                                        val cost = p.budget?.let { ", about ₹$it" } ?: ""
                                        Text("${p.category}, ${p.locality}$cost", color = Muted)
                                        isOpen(p.opens, p.closes)?.let { Text(if (it) "Open now" else "Closed now", color = Muted) }
                                    }
                                    IconButton({ directions(context, p, city) }) { Icon(Lucide.Navigation, "Directions") }
                                }
                            }
                        }
                        if (route.size > 1 && route.all { it.lat != null && it.lng != null }) OutlinedButton({
                            val points = route.map { "${it.lat},${it.lng}" }
                            val url = "https://www.google.com/maps/dir/?api=1&origin=${points.first()}&destination=${points.last()}" +
                                "&waypoints=${Uri.encode(points.drop(1).dropLast(1).joinToString("|"))}"
                            open(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }, Modifier.fillMaxWidth()) { Text("Open whole route") }
                        if (route.isNotEmpty()) TextButton({
                            val text = "Outing in $city:\n" + route.mapIndexed { i, p -> "${i + 1}. ${p.name}, ${p.locality}" }.joinToString("\n")
                            open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share plan"))
                        }, Modifier.fillMaxWidth()) { Text("Share plan") }
                    }
                }
            }
        }
    }
}
