package com.nxtspot.app

import com.composables.icons.lucide.*
import androidx.compose.foundation.lazy.rememberLazyListState
import org.json.JSONObject
import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.ui.draw.scale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

data class Place(
    val id: String, val name: String, val category: String,
    val locality: String, val about: String, val image: String,
    val lat: Double? = null, val lng: Double? = null,
    val budget: Int? = null, val opens: String = "", val closes: String = "",
    val facilities: String = "",
)

private fun JSONArray.places() = List(length()) {
    val o = getJSONObject(it)
    fun text(key: String) = if (o.isNull(key)) "" else o.optString(key)
    Place(text("id"), text("name"), text("category"), text("locality"), text("description"), text("image_url"),
        if (o.isNull("lat")) null else o.getDouble("lat"), if (o.isNull("lng")) null else o.getDouble("lng"),
        if (o.isNull("budget")) null else o.getInt("budget"), text("opens"), text("closes"),
        text("facilities"))
}

// Public read: row level security only returns approved places
suspend fun fetch(city: String): List<Place> = withContext(Dispatchers.IO) {
    val url = BuildConfig.SUPABASE_URL.trimEnd('/') +
        "/rest/v1/places?select=id,name,category,locality,description,image_url,lat,lng,budget,opens,closes,facilities" +
        "&city=eq.$city&status=eq.approved&order=name&limit=100"
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
        if (c.responseCode >= 300) throw IOException("Server error ${c.responseCode}")
        JSONArray(c.inputStream.bufferedReader().use { it.readText() }).places()
    } finally {
        c.disconnect()
    }
}

val Context.savedStore by preferencesDataStore("saved")
val SAVED = stringSetPreferencesKey("ids")
val VISITED = stringSetPreferencesKey("visited")

@Composable
fun Photo(p: Place, modifier: Modifier) = Box(modifier.background(Lavender), contentAlignment = Alignment.Center) {
    Text(p.name.take(1), style = MaterialTheme.typography.displaySmall)
    if (p.image.isNotEmpty()) AsyncImage(p.image, p.name, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
}

@Composable
private fun Heart(saved: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pop = remember { Animatable(1f) }
    var before by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) {
        if (saved && !before) {
            pop.animateTo(1.6f, tween(150))
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy))
        }
        before = saved
    }
    Surface(onClick, modifier.size(44.dp), shape = CircleShape, color = Card, contentColor = Ink) {
        Box(contentAlignment = Alignment.Center) {
            if (saved) Icon(Icons.Filled.Favorite, "Remove from saved", Modifier.scale(pop.value), Color(0xFFE0435C))
            else Icon(Lucide.Heart, "Save")
        }
    }
}

private val fade = Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PlacesList(city: String, savedOnly: Boolean, user: String, onCity: (String) -> Unit, onProfile: () -> Unit) {
    val listState = rememberLazyListState()
    var places by remember(city) { mutableStateOf<List<Place>?>(null) }
    var error by remember(city) { mutableStateOf("") }
    var category by remember(city) { mutableStateOf("") }
    var query by remember(city) { mutableStateOf("") }
    var open by remember(city) { mutableStateOf<Place?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var guides by remember(city) { mutableStateOf<List<Guide>>(emptyList()) }
    var guideId by remember(city) { mutableStateOf("") }
    var pinning by remember(city) { mutableStateOf<Place?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var openNow by remember(city) { mutableStateOf(false) }
    val lists = rememberLists()
    var mood by remember(city) { mutableStateOf("") }
    val interests = rememberInterests()
    var choosing by remember { mutableStateOf(false) }
    var planning by remember(city) { mutableStateOf(false) }
    var listName by remember { mutableStateOf("") }
    var listing by remember(city) { mutableStateOf<Place?>(null) }
    var nearMe by remember(city) { mutableStateOf(false) }
    var here by remember { mutableStateOf<android.location.Location?>(null) }
    var maxCost by remember(city) { mutableIntStateOf(0) }
    var events by remember(city) { mutableStateOf<List<Event>>(emptyList()) }
    var offers by remember(city) { mutableStateOf<List<Offer>>(emptyList()) }
    val context = LocalContext.current
    val recent by remember { context.savedStore.data.map { it[RECENT].orEmpty() } }.collectAsState("")
    LaunchedEffect(open?.id) {
        val id = open?.id ?: return@LaunchedEffect
        context.savedStore.edit { it[RECENT] = addRecent(it[RECENT].orEmpty(), id) }
    }
    var admin by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Place?>(null) }
    var deleting by remember { mutableStateOf<Place?>(null) }
    LaunchedEffect(Unit) { admin = isAdmin(context) }
    val scope = rememberCoroutineScope()
    val saved by remember { context.savedStore.data.map { it[SAVED] ?: emptySet() } }.collectAsState(emptySet())
    val visited by remember { context.savedStore.data.map { it[VISITED] ?: emptySet() } }.collectAsState(emptySet())
    fun markVisited(id: String) {
        scope.launch {
            context.savedStore.edit {
                val now = it[VISITED] ?: emptySet()
                it[VISITED] = if (id in now) now - id else now + id
            }
        }
    }
    fun toggle(id: String) {
        scope.launch {
            context.savedStore.edit {
                val now = it[SAVED] ?: emptySet()
                it[SAVED] = if (id in now) now - id else now + id
            }
        }
    }

    LaunchedEffect(city, attempt) {
        error = ""
        try {
            places = fetch(city)
        } catch (e: IOException) {
            error = "Couldn't load places. Check your connection."
        } catch (e: JSONException) {
            error = "Couldn't read the places list."
        }
        guides = loadGuides(context, city)
        events = loadEvents(context, city)
        offers = loadOffers(context, city)
        refreshing = false
    }

    val chosen = lists[listName]
    val all = places.orEmpty().filter { !savedOnly || it.id in (chosen ?: saved) }
    fun locate() {
        readLocation(context) {
            here = it
            nearMe = it != null
            if (it == null) Toast.makeText(context, "Couldn't get your location. Is it switched on?", Toast.LENGTH_LONG).show()
        }
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate()
        else Toast.makeText(context, "Allow location to sort by distance", Toast.LENGTH_LONG).show()
    }
    fun distanceTo(p: Place): Double? {
        val me = here ?: return null
        return if (p.lat != null && p.lng != null) distanceKm(me.latitude, me.longitude, p.lat, p.lng) else null
    }
    val guide = guides.firstOrNull { it.id == guideId }
    // Discovery sections show only while nothing is being filtered
    val browsing = !savedOnly && query.isEmpty() && category.isEmpty() && guide == null && mood.isEmpty() &&
        !openNow && !nearMe && maxCost == 0
    val filtered = all.filter { p ->
        (guide == null || p.id in guide.places) &&
            matchesMood(p, mood) &&
            (!openNow || isOpen(p.opens, p.closes) == true) &&
            (maxCost == 0 || (p.budget != null && p.budget <= maxCost)) &&
        (category.isEmpty() || sameCategory(p.category, category)) &&
            listOf(p.name, p.locality, p.category).any { it.contains(query.trim(), ignoreCase = true) }
    }
    val shown = if (nearMe) filtered.sortedBy { distanceTo(it) ?: Double.MAX_VALUE } else filtered
    val pad = Modifier.padding(horizontal = 20.dp)
    PullToRefreshBox(refreshing, { refreshing = true; attempt++ }) {
    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            if (savedOnly) Text("Your favs in $city", pad.statusBarsPadding().padding(top = 16.dp),
                style = MaterialTheme.typography.displaySmall)
            else Hero(city, places?.size, user, onCity, onProfile)
        }
        if (savedOnly) item {
            val name = if (chosen == null) "" else listName
            ListBar(lists, name, "$name in $city:\n" + all.joinToString("\n") { "- ${it.name}, ${it.locality}" }) { listName = it }
        }
        if (error.isNotEmpty()) item {
            Column(pad) {
                Text(error)
                TextButton({ attempt++ }) { Text("Try again") }
            }
        }
        if (places == null && error.isEmpty()) item { Skeleton() }
        item {
            TextField(query, { query = it }, pad.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search places or areas") },
                leadingIcon = { Icon(Lucide.Search, null) }, shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Card, unfocusedContainerColor = Card,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        }
        item { Text("Explore by category", pad, style = MaterialTheme.typography.headlineSmall) }
        item { CategoryGrid(category) { category = it } }
        if (category.isNotEmpty() && shown.isEmpty()) item { Text("No $category listed in $city yet.", pad) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(nearMe, {
                    if (nearMe) nearMe = false
                    else if (hasLocationPermission(context)) locate()
                    else askLocation.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                }, { Text("Near me") }, shape = CircleShape)
                FilterChip(openNow, { openNow = !openNow }, { Text("Open now") }, shape = CircleShape)
                listOf(200, 500, 1000).forEach { cost ->
                    FilterChip(maxCost == cost, { maxCost = if (maxCost == cost) 0 else cost }, { Text("Up to ₹$cost") }, shape = CircleShape)
                }
            }
        }
        if ((openNow || maxCost > 0) && all.isNotEmpty() && shown.isEmpty()) item {
            Text("Nothing matches. Places without hours or cost details are hidden by these filters.", pad)
        }
        if (all.isEmpty() && places != null) item {
            if (savedOnly) EmptyState(Lucide.Heart, if (chosen == null) "Tap the heart on a place to save it here."
                else "No places from $city in this list yet.")
            else EmptyState(Lucide.MapPin, "No places in $city yet. Check back soon.")
        }
        if (browsing && (events.isNotEmpty() || offers.isNotEmpty())) item {
            WhatsOn(events, offers, city, admin) { attempt++ }
        }
        if ((browsing || mood.isNotEmpty()) && all.isNotEmpty()) item { MoodRow(all, mood) { mood = it } }
        if ((browsing || guide != null) && guides.isNotEmpty()) {
            item { Text("Guides", pad, style = MaterialTheme.typography.headlineSmall) }
            item { GuideRow(guides, guideId) { guideId = it } }
        }
        if (browsing && places.orEmpty().isNotEmpty()) {
            if (interests.isEmpty()) item { InterestsPrompt(pad) { choosing = true } }
            else {
                val picks = forYou(all, interests, visited)
                if (picks.isNotEmpty()) item { RecentRow(picks, "For you") { open = it } }
            }
        }
        if (browsing && places.orEmpty().size > 1) item {
            Surface({ planning = true }, pad.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Night, contentColor = Color.White) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Lucide.Route, null, Modifier.size(30.dp), tint = Glow)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("Plan an outing", style = MaterialTheme.typography.titleMedium)
                        Text("Pick time, budget and what you like", style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(Lucide.ArrowRight, null)
                }
            }
        }
        if (!savedOnly && query.isEmpty() && category.isEmpty() && guide == null && mood.isEmpty() && !openNow && !nearMe && maxCost == 0 && all.isNotEmpty()) {
            all.firstOrNull { it.id in saved }?.let { next ->
                item {
                    Column(pad.clickable { open = next }) {
                        Text("Up next", color = Muted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(next.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                            Photo(next, Modifier.size(110.dp).clip(RoundedCornerShape(24.dp)))
                        }
                    }
                }
            }
            item { Text("Spots in $city", pad, style = MaterialTheme.typography.headlineSmall) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
                    items(all.take(6)) { p ->
                        Box(Modifier.size(260.dp, 320.dp).clip(RoundedCornerShape(28.dp)).clickable { open = p }) {
                            Photo(p, Modifier.fillMaxSize())
                            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(fade).padding(18.dp)) {
                                Text(p.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                                Text(p.locality, color = Color.White)
                            }
                            if (p.category.isNotEmpty()) Surface(Modifier.align(Alignment.TopStart).padding(14.dp), shape = CircleShape) {
                                Text(p.category, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                            }
                            Heart(p.id in saved, Modifier.align(Alignment.TopEnd).padding(10.dp)) { toggle(p.id) }
                        }
                    }
                }
            }
            val seen = recent.split(",").mapNotNull { id -> all.firstOrNull { it.id == id } }
            if (seen.isNotEmpty()) item { RecentRow(seen) { open = it } }
            item { Text("All places", pad, style = MaterialTheme.typography.headlineSmall) }
        }
        if (guide != null) item { Text(guide.title, pad, style = MaterialTheme.typography.headlineSmall) }
        items(shown, key = { it.id }) { p ->
            Surface({ open = p }, pad.animateItem(), shape = RoundedCornerShape(26.dp), color = Card, contentColor = Ink, shadowElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Photo(p, Modifier.size(100.dp).clip(RoundedCornerShape(20.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.name, maxLines = 2, style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Lucide.MapPin, null, Modifier.size(14.dp), tint = Muted)
                            Text(" " + p.locality.ifEmpty { city } + (distanceTo(p)?.let { ", about ${formatKm(it)}" } ?: ""), maxLines = 2, color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        if (p.category.isNotEmpty()) Surface(shape = CircleShape, color = Lavender) {
                            Text(p.category, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Heart(p.id in saved, Modifier) { toggle(p.id) }
                }
            }
        }
    }
    }

    open?.let { p ->
        Dialog({ open = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                // A new place starts at the top
                val scroll = remember(p.id) { androidx.compose.foundation.ScrollState(0) }
                Column(Modifier.verticalScroll(scroll)) {
                    Box(Modifier.fillMaxWidth().height(420.dp)) {
                        Photo(p, Modifier.fillMaxSize())
                        Box(Modifier.matchParentSize().background(fade))
                        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Surface({ open = null }, Modifier.size(44.dp), shape = CircleShape, color = Card, contentColor = Ink) {
                                Box(contentAlignment = Alignment.Center) { Icon(Lucide.ArrowLeft, "Back") }
                            }
                            Heart(p.id in saved, Modifier) { toggle(p.id) }
                        }
                        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = 24.dp, bottom = 52.dp)) {
                            if (p.category.isNotEmpty()) Text(p.category, color = Glow)
                            Text(p.name, color = Color.White, style = MaterialTheme.typography.displaySmall)
                            Text(listOf(p.locality, city).filter { it.isNotEmpty() }.joinToString(", "), color = Color(0xCCFFFFFF))
                        }
                    }
                    Column(Modifier.offset(y = (-28).dp).fillMaxWidth()
                        .background(Ivory, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .padding(24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        val been = p.id in visited
                        Button({ directions(context, p, city) }, Modifier.fillMaxWidth().height(56.dp)) {
                            Icon(Lucide.Navigation, null, Modifier.size(20.dp))
                            Text("  Get directions")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ActionCircle(Lucide.Heart, if (p.id in saved) "Liked" else "Like", p.id in saved) { toggle(p.id) }
                            ActionCircle(Lucide.CircleCheck, if (been) "Visited" else "Been here", been) {
                                markVisited(p.id)
                                Toast.makeText(context, if (been) "Removed from visited" else "Visited! +10 points", Toast.LENGTH_SHORT).show()
                            }
                            ActionCircle(Lucide.ListPlus, "Lists") { listing = p }
                            ActionCircle(Lucide.Share2, "Share") {
                                val share = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, "${p.name}, ${p.locality}, $city (found on NxtSpot)")
                                context.startActivity(Intent.createChooser(share, "Share place"))
                            }
                        }
                        val now = isOpen(p.opens, p.closes)
                        if (now != null || p.budget != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (now != null) Surface(Modifier.weight(1f), shape = RoundedCornerShape(20.dp), color = Card, contentColor = Ink) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(if (now) "Open now" else "Closed now", style = MaterialTheme.typography.titleMedium,
                                        color = if (now) Color(0xFF1B7F4B) else Color(0xFFC62828))
                                    Text("${p.opens} to ${p.closes}", color = Muted)
                                }
                            }
                            p.budget?.let {
                                Surface(Modifier.weight(1f), shape = RoundedCornerShape(20.dp), color = Card, contentColor = Ink) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("₹$it", style = MaterialTheme.typography.titleMedium)
                                        Text("per person", color = Muted)
                                    }
                                }
                            }
                        }
                        Text("About", style = MaterialTheme.typography.headlineSmall)
                        Text(p.about.ifEmpty { "No description yet." }, color = Muted)
                        Text("Facilities", style = MaterialTheme.typography.headlineSmall)
                        FacilityList(p.facilities)
                        val similar = places.orEmpty()
                            .filter { it.id != p.id && sameCategory(it.category, p.category) }
                            .sortedBy { gap(p, it) ?: Double.MAX_VALUE }.take(6)
                        if (similar.isNotEmpty()) RecentRow(similar, "Similar places", 0.dp) { open = it }
                        Reviews(p.id)
                        if (admin) {
                            HorizontalDivider()
                            Text("Admin", style = MaterialTheme.typography.titleMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                ActionCircle(Lucide.Pencil, "Edit") { editing = p }
                                ActionCircle(Lucide.Bookmark, "Guide") { pinning = p }
                                ActionCircle(Lucide.Trash2, "Delete") { deleting = p }
                            }
                        }
                    }
                }
            }
        }
    }
    listing?.let { p -> AddToList(p.id) { listing = null } }
    if (choosing) InterestsDialog { choosing = false }
    if (planning) OutingPlanner(city, places.orEmpty()) { planning = false }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${p.name}?") },
            text = { Text("This also removes its reviews and reports. It can't be undone.") },
            confirmButton = {
                TextButton({
                    deleting = null
                    scope.launch {
                        val done = try {
                            send(context, "/rest/v1/places?id=eq.${p.id}", method = "DELETE")
                            send(context, "/rest/v1/places?select=id&id=eq.${p.id}") == "[]"
                        } catch (_: IOException) {
                            false
                        }
                        Toast.makeText(context, if (done) "Listing deleted" else "Couldn't delete", Toast.LENGTH_LONG).show()
                        if (done) {
                            open = null
                            attempt++
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
        )
    }
    pinning?.let { p ->
        AddToGuide(p.id, city) {
            pinning = null
            attempt++
        }
    }
    editing?.let { p ->
        EditPlace(p, city, { editing = null }) {
            editing = null
            open = null
            attempt++
        }
    }
}

var heroVersion by mutableLongStateOf(System.currentTimeMillis() / 3_600_000)

private val coords = mapOf("Ghaziabad" to "28.67&longitude=77.45", "Noida" to "28.54&longitude=77.39", "Delhi" to "28.61&longitude=77.21")
private val blurbs = mapOf(
    "Ghaziabad" to "Markets, temples, cafés and easy evenings close to home.",
    "Noida" to "Sector hangouts, parks, malls and places to meet friends.",
    "Delhi" to "Monuments, bazaars, street food and quiet corners.",
)
private val Mint = Color(0xFF3DFCB0)

private data class Weather(val temp: Int, val feels: Int, val humidity: Int, val wind: Int, val code: Int)

private suspend fun weather(city: String): Weather? = withContext(Dispatchers.IO) {
    try {
        val c = URL("https://api.open-meteo.com/v1/forecast?current=temperature_2m,apparent_temperature," +
            "relative_humidity_2m,wind_speed_10m,weather_code&latitude=${coords[city]}").openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONObject("current")
        Weather(j.getInt("temperature_2m"), j.getInt("apparent_temperature"), j.getInt("relative_humidity_2m"),
            j.getInt("wind_speed_10m"), j.getInt("weather_code"))
    } catch (_: IOException) {
        null
    } catch (_: JSONException) {
        null
    }
}

private fun sky(code: Int) = when (code) {
    0 -> Lucide.Sun to "Clear"
    45, 48 -> Lucide.CloudFog to "Foggy"
    in 51..67, in 80..82 -> Lucide.CloudRain to "Rainy"
    in 71..77, 85, 86 -> Lucide.Snowflake to "Snowy"
    in 95..99 -> Lucide.CloudLightning to "Thunderstorm"
    else -> Lucide.Cloud to "Cloudy"
}

@Composable
private fun Stat(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, Modifier.size(16.dp), tint = Mint)
    Text(" $text", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Hero(city: String, count: Int?, user: String, onCity: (String) -> Unit, onProfile: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var now by remember(city) { mutableStateOf<Weather?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    LaunchedEffect(city) { now = weather(city) }
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greeting = if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening"
    Box(Modifier.fillMaxWidth().height(600.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
        .background(Color(0xFF0D1522))) {
        AsyncImage("${BuildConfig.SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/photos/city-$city.jpg?v=$heroVersion",
            null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x990D1522), Color(0x330D1522), Color(0xF20D1522)))))
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$greeting,", color = Color(0xCCFFFFFF))
                Text(user, color = Color.White, maxLines = 1, style = MaterialTheme.typography.headlineSmall)
            }
            Surface(onProfile, Modifier.size(48.dp), shape = CircleShape, color = Mint, contentColor = Ink) {
                Box(contentAlignment = Alignment.Center) { Text(user.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall) }
            }
        }
        androidx.compose.animation.AnimatedVisibility(shown, Modifier.align(Alignment.BottomStart),
            enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { it / 4 }) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box {
                    Surface({ menu = true }, shape = CircleShape, color = Color(0x55000000), contentColor = Color.White) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Lucide.MapPin, null, Modifier.size(16.dp), tint = Mint)
                            Text(" Change city ")
                            Icon(Lucide.ChevronDown, null, Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(menu, { menu = false }) {
                        cities.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { onCity(it); menu = false }) }
                    }
                }
                Text(city, color = Mint, style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, lineHeight = 54.sp))
                Text(blurbs[city].orEmpty(), color = Color(0xCCFFFFFF))
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Color(0x26FFFFFF), contentColor = Color.White) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val w = now
                        if (w == null) Text("Weather unavailable") else {
                            val (icon, label) = sky(w.code)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, Modifier.size(34.dp))
                                Text("  ${w.temp}°C  $label", style = MaterialTheme.typography.headlineSmall)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Stat(Lucide.Thermometer, "Feels ${w.feels}°")
                                Stat(Lucide.Droplets, "${w.humidity}%")
                                Stat(Lucide.Wind, "${w.wind} km/h")
                            }
                        }
                        Stat(Lucide.MapPin, if (count == null) "Loading places" else "$count places listed")
                        WeatherCredit()
                    }
                }
            }
        }
    }
}

fun directions(context: Context, p: Place, city: String) {
    val target = if (p.lat != null && p.lng != null) "${p.lat},${p.lng}?q=${p.lat},${p.lng}(${Uri.encode(p.name)})"
        else "0,0?q=${Uri.encode("${p.name}, ${p.locality}, $city")}"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$target")))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun WeatherCredit() {
    val context = LocalContext.current
    var show by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        IconButton({ show = true }, Modifier.size(28.dp)) {
            Icon(Lucide.Info, "About weather data", Modifier.size(16.dp), Color(0x99FFFFFF))
        }
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Weather data") },
        text = { Text("Provided by Open-Meteo.com under the CC BY 4.0 licence.") },
        confirmButton = { TextButton({ show = false }) { Text("Close") } },
        dismissButton = {
            TextButton({
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com")))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "No browser installed", Toast.LENGTH_SHORT).show()
                }
            }) { Text("Open website") }
        },
    )
}
