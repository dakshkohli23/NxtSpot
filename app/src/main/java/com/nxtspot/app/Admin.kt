package com.nxtspot.app

import android.widget.Toast
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.composables.icons.lucide.*
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import java.util.UUID
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

// Sends a signed-in request. The database, not the app, decides who may write.
suspend fun send(context: Context, path: String, body: String? = null, method: String = "POST", prefer: String = "return=minimal"): String {
    refreshSession(context)
    val token = context.authStore.data.first()[ACCESS] ?: throw IOException("Sign in again.")
    return withContext(Dispatchers.IO) {
        val c = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            c.setRequestProperty("Authorization", "Bearer $token")
            if (method == "DELETE") c.requestMethod = method
            if (body != null) {
                c.requestMethod = method
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("Prefer", prefer)
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val ok = c.responseCode < 300
            val text = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (!ok) throw IOException("Server said ${c.responseCode}: $text")
            text
        } finally {
            c.disconnect()
        }
    }
}

// Shrinks the picked photo and stores it in the public "photos" bucket
suspend fun upload(context: Context, uri: Uri, name: String): String {
    refreshSession(context)
    val token = context.authStore.data.first()[ACCESS] ?: throw IOException("Sign in again.")
    return withContext(Dispatchers.IO) {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            val big = maxOf(info.size.width, info.size.height)
            if (big > 1600) d.setTargetSize(info.size.width * 1600 / big, info.size.height * 1600 / big)
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val base = BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1/object/"
        val c = URL(base + "photos/$name").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            c.setRequestProperty("Authorization", "Bearer $token")
            c.setRequestProperty("Content-Type", "image/jpeg")
            c.setRequestProperty("x-upsert", "true")
            c.outputStream.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            if (c.responseCode >= 300) throw IOException("Upload failed (${c.responseCode}). Did you run storage.sql?")
            base + "public/photos/$name"
        } finally {
            c.disconnect()
        }
    }
}

private fun place(city: String, parts: List<String>) = JSONObject()
    .put("city", city).put("status", "approved")
    .put("name", parts[0]).put("category", parts[1])
    .put("locality", parts.getOrElse(2) { "" })
    .put("description", parts.getOrElse(3) { "" })
    

@Composable
fun AddListing(currentCity: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf(currentCity) }
    var many by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var locality by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var bulk by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var budget by remember { mutableStateOf("") }
    var opens by remember { mutableStateOf("") }
    var closes by remember { mutableStateOf("") }
    var facilities by remember { mutableStateOf("") }
    var spot by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var picking by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photo = it }
    val pickHeader = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            stage = "Uploading header photo..."
            try {
                upload(context, uri, "city-$city.jpg")
                heroVersion = System.currentTimeMillis()
                toast("$city header photo updated")
            } catch (e: IOException) {
                toast(e.message.orEmpty())
            }
            busy = false
        }
    }
    val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    fun save() {
        val rows = if (many) bulk.lines().filter { it.isNotBlank() }.map { l -> l.split("|").map { it.trim() } }
            else listOf(listOf(name.trim(), category, locality.trim(), about.trim()))
        if (rows.isEmpty() || rows.any { it.size < 2 || it[0].isEmpty() || it[1].isEmpty() }) {
            toast("Every place needs a name and a category")
            return
        }
        busy = true
        scope.launch {
            try {
                val list = JSONArray()
                rows.forEach { list.put(place(city, it)) }
                val point = spot
                if (!many && point != null) list.getJSONObject(0).put("lat", point.first).put("lng", point.second)
                if (!many) list.getJSONObject(0).put("budget", budget.toIntOrNull() ?: JSONObject.NULL)
                    .put("opens", opens).put("closes", closes).put("facilities", facilities)
                val picked = photo
                if (!many && picked != null) {
                    stage = "Uploading photo..."
                    list.getJSONObject(0).put("image_url", upload(context, picked, "${UUID.randomUUID()}.jpg"))
                }
                stage = "Saving listing..."
                send(context, "/rest/v1/places", list.toString())
                toast("Added ${rows.size} to $city")
                name = ""; locality = ""; about = ""; bulk = ""; category = ""; photo = null; budget = ""; opens = ""; closes = ""; facilities = ""; spot = null
            } catch (e: IOException) {
                toast(e.message.orEmpty())
            }
            busy = false
        }
    }

    Dialog({ if (!busy) onClose() }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val pad = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                DarkHeader("New listing", "Add a place people will enjoy.") { if (!busy) onClose() }
                Row(pad, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cities.forEach { FilterChip(city == it, { city = it }, { Text(it) }) }
                }
                Row(pad, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!many, { many = false }, { Text("One place") })
                    FilterChip(many, { many = true }, { Text("Many at once") })
                }
                if (many) {
                    Text("One per line: name | category | locality | description", pad, color = Muted)
                    OutlinedTextField(bulk, { bulk = it }, pad, minLines = 8)
                } else {
                    Surface({ pickPhoto.launch(images) }, pad.height(176.dp), shape = RoundedCornerShape(24.dp), color = Lavender) {
                        Box(contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Lucide.ImagePlus, null, Modifier.size(36.dp))
                                Text("Add a photo")
                            }
                            photo?.let { AsyncImage(it, "Selected photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        }
                    }
                    Text(if (category.isEmpty()) "Pick a category" else "Category: $category", pad)
                    CategoryGrid(category) { category = it }
                    OutlinedTextField(name, { name = it }, pad, label = { Text("Name") }, singleLine = true,
                        leadingIcon = { Icon(Lucide.Store, null) })
                    OutlinedTextField(locality, { locality = it }, pad, label = { Text("Locality") }, singleLine = true,
                        leadingIcon = { Icon(Lucide.MapPin, null) })
                    OutlinedTextField(about, { about = it }, pad, label = { Text("Description") }, minLines = 3)
                }
                if (!many) TimingFields(budget, { budget = it }, opens, { opens = it }, closes, { closes = it }, pad)
                if (!many) FacilityPicker(facilities, pad) { facilities = it }
                if (!many) OutlinedButton({ picking = true }, pad.height(48.dp)) {
                    Icon(Lucide.MapPin, null)
                    Text(if (spot == null) " Set map location" else " Location set. Change")
                }
                if (picking) LocationPicker(cityCenter(city), { picking = false }) { a, b -> spot = a to b; picking = false }
                if (busy) {
                    LinearProgressIndicator(pad)
                    Text(stage, pad)
                }
                Button({ save() }, pad.height(48.dp), enabled = !busy) {
                    Icon(Lucide.Plus, null)
                    Text(if (many) " Add all places" else " Publish listing")
                }
                OutlinedButton({ pickHeader.launch(images) }, pad.height(48.dp), enabled = !busy) {
                    Icon(Lucide.ImagePlus, null)
                    Text(" Set $city header photo")
                }
            }
        }
    }
}

@Composable
fun WelcomePhotoButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val note = try {
                upload(context, uri, "welcome.jpg")
                heroVersion = System.currentTimeMillis()
                "Welcome screen photo updated"
            } catch (e: IOException) {
                e.message.orEmpty()
            }
            Toast.makeText(context, note, Toast.LENGTH_LONG).show()
            busy = false
        }
    }
    OutlinedButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        Modifier.fillMaxWidth().height(48.dp), enabled = !busy) {
        Icon(Lucide.ImagePlus, null, Modifier.size(16.dp))
        Text(if (busy) "  Uploading..." else "  App welcome screen photo")
    }
}
