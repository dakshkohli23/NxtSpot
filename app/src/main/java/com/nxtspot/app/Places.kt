package com.nxtspot.app

import com.composables.icons.lucide.*
import androidx.compose.foundation.lazy.rememberLazyListState
import org.json.JSONObject
import androidx.compose.foundation.border
import android.content.Context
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
)

private fun JSONArray.places() = List(length()) {
    val o = getJSONObject(it)
    fun text(key: String) = if (o.isNull(key)) "" else o.optString(key)
    Place(text("id"), text("name"), text("category"), text("locality"), text("description"), text("image_url"))
}

// Public read: row level security only returns approved places
private suspend fun fetch(city: String): List<Place> = withContext(Dispatchers.IO) {
    val url = BuildConfig.SUPABASE_URL.trimEnd('/') +
        "/rest/v1/places?select=id,name,category,locality,description,image_url" +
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

private val Context.savedStore by preferencesDataStore("saved")
private val SAVED = stringSetPreferencesKey("ids")

@Composable
private fun Photo(p: Place, modifier: Modifier) = Box(modifier.background(Lavender), contentAlignment = Alignment.Center) {
    Text(p.name.take(1), style = MaterialTheme.typography.displaySmall)
    if (p.image.isNotEmpty()) AsyncImage(p.image, p.name, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
}

@Composable
private fun Heart(saved: Boolean, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick, modifier.size(44.dp), shape = CircleShape, color = Color.White) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Lucide.Heart, if (saved) "Remove from saved" else "Save",
                tint = if (saved) Color(0xFFE0435C) else Ink)
        }
    }

private val fade = Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))

@Composable
fun PlacesList(city: String, savedOnly: Boolean, onCity: (String) -> Unit, onProfile: () -> Unit) {
    val listState = rememberLazyListState()
    var places by remember(city) { mutableStateOf<List<Place>?>(null) }
    var error by remember(city) { mutableStateOf("") }
    var category by remember(city) { mutableStateOf("") }
    var query by remember(city) { mutableStateOf("") }
    var open by remember(city) { mutableStateOf<Place?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    var admin by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Place?>(null) }
    LaunchedEffect(Unit) { admin = isAdmin(context) }
    val scope = rememberCoroutineScope()
    val saved by remember { context.savedStore.data.map { it[SAVED] ?: emptySet() } }.collectAsState(emptySet())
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
    }

    val all = places.orEmpty().filter { !savedOnly || it.id in saved }
    val shown = all.filter { p ->
        (category.isEmpty() || p.category == category) &&
            listOf(p.name, p.locality, p.category).any { it.contains(query.trim(), ignoreCase = true) }
    }
    val pad = Modifier.padding(horizontal = 20.dp)
    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            if (savedOnly) Text("Your favs in $city", pad.statusBarsPadding().padding(top = 16.dp),
                style = MaterialTheme.typography.displaySmall)
            else Hero(city, places?.size, onProfile)
        }
        if (error.isNotEmpty()) item {
            Column(pad) {
                Text(error)
                TextButton({ attempt++ }) { Text("Try again") }
            }
        }
        if (places == null && error.isEmpty()) item { LinearProgressIndicator(pad.fillMaxWidth()) }
        item {
            TextField(query, { query = it }, pad.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search places or areas") },
                leadingIcon = { Icon(Lucide.Search, null) }, shape = CircleShape,
                trailingIcon = { CityButton(city, onCity) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
                items(all.filter { it.category.isNotEmpty() }.distinctBy { it.category }) { c ->
                    val on = category == c.category
                    Column(Modifier.width(68.dp).clickable { category = if (on) "" else c.category },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Photo(c.copy(name = c.category), Modifier.size(64.dp)
                            .border(2.dp, if (on) Accent else Color.Transparent, CircleShape).padding(4.dp).clip(CircleShape))
                        Text(c.category, maxLines = 1, style = MaterialTheme.typography.labelMedium,
                            color = if (on) Accent else Ink)
                    }
                }
            }
        }
        if (all.isEmpty() && places != null) item {
            Text(modifier = pad, text = if (savedOnly) "Tap the heart on a place to save it here." else "No places in $city yet.")
        }
        if (!savedOnly && query.isEmpty() && category.isEmpty() && all.isNotEmpty()) {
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
            item { Text("All places", pad, style = MaterialTheme.typography.headlineSmall) }
        }
        items(shown) { p ->
            Surface({ open = p }, pad, shape = RoundedCornerShape(22.dp), color = Color.White) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Photo(p, Modifier.size(76.dp).clip(RoundedCornerShape(16.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(listOf(p.category, p.locality).filter { it.isNotEmpty() }.joinToString(", "), color = Muted)
                    }
                    Heart(p.id in saved, Modifier) { toggle(p.id) }
                }
            }
        }
    }

    open?.let { p ->
        Dialog({ open = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(32.dp))) {
                        Photo(p, Modifier.fillMaxSize())
                        Surface({ open = null }, Modifier.padding(14.dp).size(44.dp), shape = CircleShape, color = Color.White) {
                            Box(contentAlignment = Alignment.Center) { Icon(Lucide.ArrowLeft, "Back") }
                        }
                        Heart(p.id in saved, Modifier.align(Alignment.TopEnd).padding(14.dp)) { toggle(p.id) }
                    }
                    Text(p.name, style = MaterialTheme.typography.displaySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Lucide.MapPin, null, Modifier.size(20.dp), tint = Accent)
                        Text(listOf(p.locality, city).filter { it.isNotEmpty() }.joinToString(", "), color = Muted)
                    }
                    if (p.category.isNotEmpty()) SuggestionChip({}, { Text(p.category) }, shape = CircleShape)
                    if (p.about.isNotEmpty()) {
                        Text("About", style = MaterialTheme.typography.headlineSmall)
                        Text(p.about, color = Muted)
                    }
                    Button({
                        val where = Uri.encode("${p.name}, ${p.locality}, $city")
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$where")))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show()
                        }
                    }, Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Get directions") }
                    if (admin) OutlinedButton({ editing = p }, Modifier.fillMaxWidth().height(52.dp)) { Text("Edit listing") }
                }
            }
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

@Composable
private fun CityButton(city: String, onCity: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.padding(end = 6.dp)) {
        Surface({ menu = true }, shape = CircleShape, color = Accent, contentColor = Color.White) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(city, style = MaterialTheme.typography.labelMedium)
                Icon(Lucide.ChevronDown, "Change city", Modifier.size(14.dp))
            }
        }
        DropdownMenu(menu, { menu = false }) {
            cities.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { onCity(it); menu = false }) }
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

private suspend fun temperature(city: String): String = withContext(Dispatchers.IO) {
    try {
        val c = URL("https://api.open-meteo.com/v1/forecast?current=temperature_2m&latitude=${coords[city]}")
            .openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        "${json.getJSONObject("current").getDouble("temperature_2m").toInt()}°C"
    } catch (_: IOException) {
        ""
    } catch (_: JSONException) {
        ""
    }
}

@Composable
private fun Hero(city: String, count: Int?, onProfile: () -> Unit) {
    var temp by remember(city) { mutableStateOf("") }
    LaunchedEffect(city) { temp = temperature(city) }
    Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(onProfile, Modifier.size(48.dp), shape = CircleShape, color = Color.White, shadowElevation = 2.dp) {
                Box(contentAlignment = Alignment.Center) { Icon(Lucide.User, "Profile") }
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text("Hello, explorer", style = MaterialTheme.typography.titleMedium)
                Text("NxtSpot", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Let's plan your day", style = MaterialTheme.typography.displaySmall)
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF3A3432))) {
            AsyncImage("${BuildConfig.SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/photos/city-$city.jpg?v=$heroVersion",
                null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(fade))
            Surface(Modifier.align(Alignment.TopEnd).padding(12.dp), shape = RoundedCornerShape(16.dp),
                color = Accent, contentColor = Color.White) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(temp.ifEmpty { "--" }, style = MaterialTheme.typography.headlineSmall)
                    Text("Weather by Open-Meteo.com", style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                Text(city, color = Color.White, style = MaterialTheme.typography.displaySmall)
                Text(if (count == null) "Loading places" else "$count places listed", color = Color.White)
            }
        }
    }
}
