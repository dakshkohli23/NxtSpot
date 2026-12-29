package com.nxtspot.app

import com.composables.icons.lucide.*
import androidx.compose.foundation.lazy.rememberLazyListState
import org.json.JSONObject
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

private data class Place(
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
            else Hero(city, places?.size, onCity, onProfile) { scope.launch { listState.animateScrollToItem(1) } }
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
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                all.map { it.category }.filter { it.isNotEmpty() }.distinct().forEach {
                    FilterChip(category == it, { category = if (category == it) "" else it }, { Text(it) }, shape = CircleShape)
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
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    Box(Modifier.fillMaxWidth().height(400.dp)) {
                        Photo(p, Modifier.fillMaxSize())
                        Surface({ open = null }, Modifier.padding(16.dp).size(44.dp), shape = CircleShape, color = Color.White) {
                            Box(contentAlignment = Alignment.Center) { Icon(Lucide.ArrowLeft, "Back") }
                        }
                        Heart(p.id in saved, Modifier.align(Alignment.TopEnd).padding(16.dp)) { toggle(p.id) }
                        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(fade).padding(24.dp)) {
                            Text(p.locality, color = Color.White)
                            Text(p.name, color = Color.White, style = MaterialTheme.typography.displaySmall)
                        }
                    }
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (p.category.isNotEmpty()) SuggestionChip({}, { Text(p.category) }, shape = CircleShape)
                        if (p.about.isNotEmpty()) {
                            Text("About", style = MaterialTheme.typography.headlineSmall)
                            Text(p.about)
                        }
                        Button({
                            val where = Uri.encode("${p.name}, ${p.locality}, $city")
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$where")))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show()
                            }
                        }, Modifier.fillMaxWidth().height(56.dp)) { Text("Get directions") }
                    }
                }
            }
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
private fun Hero(city: String, count: Int?, onCity: (String) -> Unit, onProfile: () -> Unit, onSee: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var temp by remember(city) { mutableStateOf("") }
    LaunchedEffect(city) { temp = temperature(city) }
    Box(Modifier.fillMaxWidth().height(620.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
        .background(Color(0xFF0D1522))) {
        AsyncImage("${BuildConfig.SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/photos/city-$city.jpg?v=$heroVersion",
            null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x660D1522), Color(0x330D1522), Color(0xF20D1522)))))
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("NxtSpot", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.weight(1f))
            Box {
                Surface({ menu = true }, shape = CircleShape, color = Color(0x55000000), contentColor = Color.White) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(city)
                        Icon(Lucide.ChevronDown, "Change city", Modifier.padding(start = 6.dp).size(18.dp))
                    }
                }
                DropdownMenu(menu, { menu = false }) {
                    cities.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { onCity(it); menu = false }) }
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(onProfile, Modifier.size(44.dp), shape = CircleShape, color = Color.White) {
                Box(contentAlignment = Alignment.Center) { Icon(Lucide.User, "Profile") }
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("You're here. Now what?", color = Color(0xCCFFFFFF))
            Text(city, color = Mint, style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, lineHeight = 54.sp))
            Text(blurbs[city].orEmpty(), color = Color(0xCCFFFFFF))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Color(0x22FFFFFF), contentColor = Color.White) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Lucide.Cloud, null)
                        Text(if (temp.isEmpty()) "Weather unavailable" else "$temp right now")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Lucide.MapPin, null, tint = Mint)
                        Text(if (count == null) "Loading places" else "$count places listed")
                    }
                    Button(onSee, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("What's on") }
                    Text("Weather by Open-Meteo.com", color = Color(0x99FFFFFF), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
