package com.nxtspot.app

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
fun AdminScreen(currentCity: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var admin by remember { mutableStateOf<Boolean?>(null) }
    var city by remember { mutableStateOf(currentCity) }
    var many by remember { mutableStateOf(false) }
    val fields = remember { mutableStateListOf("", "", "", "") }
    var bulk by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photo = it }
    val pickHeader = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            message = "Uploading..."
            try {
                upload(context, uri, "city-$city.jpg")
                heroVersion = System.currentTimeMillis()
                message = "$city header photo updated."
            } catch (e: IOException) {
                message = e.message.orEmpty()
            }
        }
    }
    val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    LaunchedEffect(Unit) {
        try {
            admin = send(context, "/rest/v1/admins?select=user_id").startsWith("[{")
        } catch (e: IOException) {
            message = e.message.orEmpty()
        }
    }

    fun save() {
        val rows = if (many) bulk.lines().filter { it.isNotBlank() }.map { line -> line.split("|").map { it.trim() } }
            else listOf(fields.map { it.trim() })
        val bad = rows.indexOfFirst { it.size < 2 || it[0].isEmpty() || it[1].isEmpty() }
        if (rows.isEmpty() || bad >= 0) {
            message = if (many) "Line ${bad + 1} needs a name and a category." else "Enter a name and a category."
            return
        }
        busy = true
        message = ""
        scope.launch {
            try {
                val list = JSONArray()
                rows.forEach { list.put(place(city, it)) }
                val picked = photo
                if (!many && picked != null) {
                    list.getJSONObject(0).put("image_url", upload(context, picked, "${UUID.randomUUID()}.jpg"))
                }
                send(context, "/rest/v1/places", list.toString())
                message = "Added ${rows.size} to $city."
                bulk = ""
                photo = null
                for (i in fields.indices) fields[i] = ""
            } catch (e: IOException) {
                message = e.message.orEmpty()
            }
            busy = false
        }
    }

    Column(
        Modifier.imePadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (admin) {
            null -> Text(message)
            false -> {}
            true -> {
                Text("Add place", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cities.forEach { FilterChip(city == it, { city = it }, { Text(it) }) }
                }
                TextButton({ many = !many; message = "" }) {
                    Text(if (many) "Add one place" else "Add many at once")
                }
                if (many) {
                    Text("One place per line: name | category | locality | description", color = Muted)
                    OutlinedTextField(bulk, { bulk = it }, Modifier.fillMaxWidth(), minLines = 6)
                } else {
                    listOf("Name", "Category", "Locality", "Description").forEachIndexed { i, label ->
                        OutlinedTextField(fields[i], { fields[i] = it }, Modifier.fillMaxWidth(), label = { Text(label) })
                    }
                }
                if (!many) OutlinedButton({ pickPhoto.launch(images) }) {
                    Text(if (photo == null) "Choose photo" else "Photo selected. Change")
                }
                OutlinedButton({ pickHeader.launch(images) }) { Text("Set $city header photo") }
                Button({ save() }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(if (many) "Add all places" else "Add place")
                }
                if (message.isNotEmpty()) Text(message)
            }
        }
    }
}
