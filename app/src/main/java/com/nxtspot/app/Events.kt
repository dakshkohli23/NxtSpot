package com.nxtspot.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Event(val id: String, val title: String, val venue: String, val date: String, val time: String, val details: String)

private fun iso(millis: Long, utc: Boolean) = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    .apply { if (utc) timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))

private fun pretty(date: String, pattern: String): String {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date) ?: return date
    return SimpleDateFormat(pattern, Locale.US).format(parsed)
}

// Only today's and later events are requested
suspend fun loadEvents(context: Context, city: String): List<Event> = try {
    val a = JSONArray(send(context, "/rest/v1/events?select=id,title,venue,event_date,event_time,details" +
        "&city=eq.$city&event_date=gte.${iso(System.currentTimeMillis(), false)}&order=event_date&limit=20"))
    List(a.length()) {
        val o = a.getJSONObject(it)
        Event(o.getString("id"), o.getString("title"), o.getString("venue"), o.getString("event_date"),
            o.optString("event_time"), o.optString("details"))
    }
} catch (_: IOException) {
    emptyList()
} catch (_: JSONException) {
    emptyList()
}

@Composable
fun EventRow(events: List<Event>, city: String, admin: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<Event?>(null) }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(events) { e ->
            Surface({ open = e }, Modifier.width(280.dp), shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 2.dp) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(Modifier.size(64.dp), shape = RoundedCornerShape(18.dp), color = Ink, contentColor = Color.White) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(pretty(e.date, "d"), style = MaterialTheme.typography.headlineSmall)
                            Text(pretty(e.date, "MMM"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(e.title, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                        Text(e.venue, maxLines = 1, color = Muted)
                        if (e.time.isNotEmpty()) Text(e.time, color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    open?.let { e ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(e.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${pretty(e.date, "EEEE, d MMMM")}  ${e.time}")
                    Text(e.venue, color = Muted)
                    if (e.details.isNotEmpty()) Text(e.details)
                    TextButton({
                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                            "${e.title} at ${e.venue}, $city on ${pretty(e.date, "d MMM")} ${e.time}")
                        context.startActivity(Intent.createChooser(share, "Share event"))
                    }) { Text("Share") }
                    if (admin) TextButton({
                        open = null
                        scope.launch {
                            try {
                                send(context, "/rest/v1/events?id=eq.${e.id}", method = "DELETE")
                                onChanged()
                            } catch (x: IOException) {
                                Toast.makeText(context, x.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("Delete event", color = Color(0xFFC62828)) }
                }
            },
            confirmButton = {
                TextButton({
                    val map = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode("${e.venue}, $city")}"))
                    try {
                        context.startActivity(map)
                    } catch (_: android.content.ActivityNotFoundException) {
                        Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Directions") }
            },
            dismissButton = { TextButton({ open = null }) { Text("Close") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEvent(currentCity: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf(currentCity) }
    var title by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val dates = rememberDatePickerState()
    val date = dates.selectedDateMillis?.let { iso(it, true) }
    val past = date != null && date < iso(System.currentTimeMillis(), false)

    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("New event") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cities.forEach { FilterChip(city == it, { city = it }, { Text(it) }) }
                OutlinedTextField(title, { title = it.take(60) }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(venue, { venue = it.take(80) }, label = { Text("Venue") }, singleLine = true)
                OutlinedButton({ picking = true }) {
                    Icon(Lucide.Calendar, null, Modifier.size(18.dp))
                    Text("  " + (date?.let { pretty(it, "d MMMM yyyy") } ?: "Choose date"))
                }
                if (past) Text("Pick today or a later date.", color = Color(0xFFC62828))
                OutlinedTextField(time, { time = it.take(30) }, label = { Text("Time, e.g. 7 PM") }, singleLine = true)
                OutlinedTextField(details, { details = it.take(500) }, label = { Text("Details") }, minLines = 3)
            }
        },
        confirmButton = {
            TextButton({
                busy = true
                scope.launch {
                    try {
                        val body = JSONObject().put("city", city).put("title", title.trim()).put("venue", venue.trim())
                            .put("event_date", date).put("event_time", time.trim()).put("details", details.trim())
                        send(context, "/rest/v1/events", body.toString())
                        Toast.makeText(context, "Event published", Toast.LENGTH_SHORT).show()
                        onClose()
                    } catch (e: IOException) {
                        Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                    }
                    busy = false
                }
            }, enabled = !busy && title.isNotBlank() && venue.isNotBlank() && date != null && !past) { Text("Publish") }
        },
        dismissButton = { TextButton(onClose, enabled = !busy) { Text("Cancel") } },
    )
    if (picking) DatePickerDialog(
        onDismissRequest = { picking = false },
        confirmButton = { TextButton({ picking = false }) { Text("OK") } },
    ) { DatePicker(dates) }
}
