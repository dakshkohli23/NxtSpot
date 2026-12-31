package com.nxtspot.app

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.launch
import org.json.JSONObject

// Only decides whether to show the button. The database enforces the rule.
suspend fun isAdmin(context: Context): Boolean = try {
    send(context, "/rest/v1/admins?select=user_id").startsWith("[{")
} catch (_: IOException) {
    false
}

@Composable
fun EditPlace(p: Place, currentCity: String, onClose: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(p.name) }
    var category by remember { mutableStateOf(p.category) }
    var locality by remember { mutableStateOf(p.locality) }
    var about by remember { mutableStateOf(p.about) }
    var city by remember { mutableStateOf(currentCity) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var lat by remember { mutableStateOf(p.lat) }
    var budget by remember { mutableStateOf(p.budget?.toString().orEmpty()) }
    var opens by remember { mutableStateOf(p.opens) }
    var closes by remember { mutableStateOf(p.closes) }
    var facilities by remember { mutableStateOf(p.facilities) }
    var lng by remember { mutableStateOf(p.lng) }
    var picking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photo = it }

    fun save() {
        if (name.isBlank() || category.isBlank()) {
            message = "Name and category are required."
            return
        }
        busy = true
        message = "Saving..."
        scope.launch {
            try {
                val body = JSONObject().put("name", name.trim()).put("category", category.trim())
                    .put("locality", locality.trim()).put("description", about.trim()).put("city", city)
                body.put("budget", budget.toIntOrNull() ?: JSONObject.NULL).put("opens", opens).put("closes", closes).put("facilities", facilities)
                if (lat != null && lng != null) body.put("lat", lat).put("lng", lng)
                photo?.let { body.put("image_url", upload(context, it, "${UUID.randomUUID()}.jpg")) }
                val result = send(context, "/rest/v1/places?id=eq.${p.id}", body.toString(),
                    "PATCH", "return=representation")
                if (result.startsWith("[{")) {
                    android.widget.Toast.makeText(context, "Listing updated", android.widget.Toast.LENGTH_SHORT).show()
                    onSaved()
                }
                else message = "Not saved. Run edit.sql and check you're an admin."
            } catch (e: IOException) {
                message = e.message.orEmpty()
            }
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Edit listing") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") })
                Text("Category: $category")
                CategoryGrid(category) { if (it.isNotEmpty()) category = it }
                OutlinedTextField(locality, { locality = it }, label = { Text("Locality") })
                OutlinedTextField(about, { about = it }, label = { Text("Description") }, minLines = 3)
                cities.forEach { FilterChip(city == it, { city = it }, { Text(it) }) }
                OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (photo == null) "Change photo" else "New photo selected")
                }
                TimingFields(budget, { budget = it }, opens, { opens = it }, closes, { closes = it })
                FacilityPicker(facilities) { facilities = it }
                OutlinedButton({ picking = true }) { Text(if (lat == null) "Set map location" else "Location set. Change") }
                if (message.isNotEmpty()) Text(message)
            }
        },
        confirmButton = { TextButton({ save() }, enabled = !busy) { Text("Save") } },
        dismissButton = { TextButton(onClose, enabled = !busy) { Text("Cancel") } },
    )
    if (picking) {
        val start = lat?.let { a -> lng?.let { b -> org.osmdroid.util.GeoPoint(a, b) } } ?: cityCenter(city)
        LocationPicker(start, { picking = false }) { a, b -> lat = a; lng = b; picking = false }
    }
}
