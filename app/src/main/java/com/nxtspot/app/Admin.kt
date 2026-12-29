package com.nxtspot.app

import android.content.Context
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
private suspend fun send(context: Context, path: String, body: String? = null): String {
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
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("Prefer", "return=minimal")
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

private fun place(city: String, parts: List<String>) = JSONObject()
    .put("city", city).put("status", "approved")
    .put("name", parts[0]).put("category", parts[1])
    .put("locality", parts.getOrElse(2) { "" })
    .put("description", parts.getOrElse(3) { "" })
    .put("image_url", parts.getOrElse(4) { "" })

@Composable
fun AdminScreen(currentCity: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var admin by remember { mutableStateOf<Boolean?>(null) }
    var city by remember { mutableStateOf(currentCity) }
    var many by remember { mutableStateOf(false) }
    val fields = remember { mutableStateListOf("", "", "", "", "") }
    var bulk by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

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
                send(context, "/rest/v1/places", list.toString())
                message = "Added ${rows.size} to $city."
                bulk = ""
                for (i in fields.indices) fields[i] = ""
            } catch (e: IOException) {
                message = e.message.orEmpty()
            }
            busy = false
        }
    }

    Column(
        Modifier.imePadding().verticalScroll(rememberScrollState()).padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (admin) {
            null -> Text(message.ifEmpty { "Checking access..." })
            false -> Text("Only admins can add places.")
            true -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cities.forEach { FilterChip(city == it, { city = it }, { Text(it) }) }
                }
                TextButton({ many = !many; message = "" }) {
                    Text(if (many) "Add one place" else "Add many at once")
                }
                if (many) {
                    Text("One place per line: name | category | locality | description | photo link", color = Muted)
                    OutlinedTextField(bulk, { bulk = it }, Modifier.fillMaxWidth(), minLines = 6)
                } else {
                    listOf("Name", "Category", "Locality", "Description", "Photo link (https)").forEachIndexed { i, label ->
                        OutlinedTextField(fields[i], { fields[i] = it }, Modifier.fillMaxWidth(), label = { Text(label) })
                    }
                }
                Button({ save() }, Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(if (many) "Add all places" else "Add place")
                }
                if (message.isNotEmpty()) Text(message)
            }
        }
    }
}
