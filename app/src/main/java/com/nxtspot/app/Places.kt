package com.nxtspot.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Search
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
            Icon(if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, if (saved) "Remove from saved" else "Save")
        }
    }

private val fade = Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))

@Composable
fun PlacesList(city: String, savedOnly: Boolean = false) {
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

    val all = places?.filter { !savedOnly || it.id in saved }
    if (error.isNotEmpty()) {
        Text(error)
        TextButton({ attempt++ }) { Text("Try again") }
    }
    if (all == null) {
        if (error.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    val shown = all.filter { p ->
        (category.isEmpty() || p.category == category) &&
            listOf(p.name, p.locality, p.category).any { it.contains(query.trim(), ignoreCase = true) }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
        item {
            TextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search places or areas") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) }, shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                all.map { it.category }.filter { it.isNotEmpty() }.distinct().forEach {
                    FilterChip(category == it, { category = if (category == it) "" else it }, { Text(it) }, shape = CircleShape)
                }
            }
        }
        if (all.isEmpty()) item {
            Text(if (savedOnly) "Tap the heart on a place to save it here." else "No places in $city yet.")
        }
        if (!savedOnly && query.isEmpty() && category.isEmpty() && all.isNotEmpty()) {
            item { Text("Around $city", style = MaterialTheme.typography.headlineSmall) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(all.take(6)) { p ->
                        Box(Modifier.size(260.dp, 320.dp).clip(RoundedCornerShape(28.dp)).clickable { open = p }) {
                            Photo(p, Modifier.fillMaxSize())
                            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(fade).padding(18.dp)) {
                                Text(p.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                                Text(p.locality, color = Color.White)
                            }
                            Heart(p.id in saved, Modifier.align(Alignment.TopEnd).padding(10.dp)) { toggle(p.id) }
                        }
                    }
                }
            }
            item { Text("All places", style = MaterialTheme.typography.headlineSmall) }
        }
        items(shown) { p ->
            Surface({ open = p }, shape = RoundedCornerShape(22.dp), color = Color.White) {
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
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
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
