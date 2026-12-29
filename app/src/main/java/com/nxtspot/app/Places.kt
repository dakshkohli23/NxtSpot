package com.nxtspot.app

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

private data class Place(val name: String, val category: String, val locality: String, val about: String)

private fun JSONArray.places() = List(length()) {
    val o = getJSONObject(it)
    fun text(key: String) = if (o.isNull(key)) "" else o.optString(key)
    Place(text("name"), text("category"), text("locality"), text("description"))
}

// Public read: row level security only returns approved places
private suspend fun fetch(city: String): List<Place> = withContext(Dispatchers.IO) {
    val url = BuildConfig.SUPABASE_URL.trimEnd('/') +
        "/rest/v1/places?select=name,category,locality,description" +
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

@Composable
fun PlacesList(city: String) {
    var places by remember(city) { mutableStateOf<List<Place>?>(null) }
    var error by remember(city) { mutableStateOf("") }
    var category by remember(city) { mutableStateOf("") }
    var query by remember(city) { mutableStateOf("") }
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }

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

    val all = places
    Column(Modifier.padding(top = 16.dp)) {
        if (error.isNotEmpty()) {
            Text(error)
            TextButton({ attempt++ }) { Text("Try again") }
        }
        when {
            all == null -> if (error.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
            all.isEmpty() -> {
                Text("No places in $city yet.")
                TextButton({ attempt++ }) { Text("Refresh") }
            }
            else -> {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                    label = { Text("Search name, area or category") }, singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    all.map { it.category }.filter { it.isNotEmpty() }.distinct().forEach {
                        FilterChip(category == it, { category = if (category == it) "" else it }, { Text(it) })
                    }
                }
                LazyColumn {
                    items(all.filter { p ->
                        (category.isEmpty() || p.category == category) &&
                            listOf(p.name, p.locality, p.category).any { it.contains(query.trim(), ignoreCase = true) }
                    }) { p ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                            Text(p.name, style = MaterialTheme.typography.headlineSmall)
                            Text(listOf(p.category, p.locality).filter { it.isNotEmpty() }.joinToString(", "), color = Muted)
                            if (p.about.isNotEmpty()) Text(p.about, Modifier.padding(top = 4.dp))
                            TextButton({
                                val where = Uri.encode("${p.name}, ${p.locality}, $city")
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$where")))
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("Directions") }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
