package com.nxtspot.app

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private data class Review(val id: String, val userId: String, val author: String, val rating: Int, val body: String)

@Composable
private fun Stars(rating: Int, onPick: ((Int) -> Unit)? = null) = Row {
    (1..5).forEach { n ->
        val tint = if (n <= rating) Color(0xFFF5A623) else Color(0xFFD5D3D0)
        if (onPick == null) Icon(Lucide.Star, null, Modifier.size(16.dp), tint)
        else IconButton({ onPick(n) }) { Icon(Lucide.Star, "$n stars", Modifier.size(30.dp), tint) }
    }
}

@Composable
fun Reviews(placeId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reviews by remember(placeId) { mutableStateOf<List<Review>?>(null) }
    var me by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var admin by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var writing by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var rating by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun toast(s: String) = Toast.makeText(context, s, Toast.LENGTH_LONG).show()

    LaunchedEffect(placeId, reload) {
        val stored = context.authStore.data.first()
        me = stored[USER].orEmpty()
        author = stored[NAME] ?: stored[EMAIL].orEmpty().substringBefore('@')
        admin = isAdmin(context)
        try {
            val a = JSONArray(send(context,
                "/rest/v1/place_reviews?select=id,user_id,author,rating,body&place_id=eq.$placeId&order=created_at.desc&limit=30"))
            reviews = List(a.length()) {
                val o = a.getJSONObject(it)
                Review(o.getString("id"), o.getString("user_id"), o.getString("author"), o.getInt("rating"), o.optString("body"))
            }
            error = ""
        } catch (_: IOException) {
            error = "Couldn't load reviews."
        } catch (_: JSONException) {
            error = "Couldn't read reviews."
        }
    }

    fun submit(done: String, block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
                toast(done)
                writing = false
                reporting = false
                reload++
            } catch (e: IOException) {
                toast(e.message.orEmpty())
            }
            busy = false
        }
    }

    val list = reviews.orEmpty()
    val mine = list.firstOrNull { it.userId == me }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Reviews", style = MaterialTheme.typography.headlineSmall)
        if (error.isNotEmpty()) Text(error)
        else if (reviews == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (list.isEmpty()) Text("No reviews yet. Be the first.", color = Muted)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            val average = list.sumOf { it.rating }.toDouble() / list.size
            Text(String.format(java.util.Locale.US, "%.1f  ", average), style = MaterialTheme.typography.displaySmall)
            Column {
                Stars(Math.round(average).toInt())
                Text(if (list.size == 1) "1 review" else "${list.size} recent reviews", color = Muted)
            }
        }
        list.forEach { r ->
            Surface(shape = RoundedCornerShape(18.dp), color = Card, contentColor = Ink) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.author, style = MaterialTheme.typography.titleMedium)
                            Stars(r.rating)
                        }
                        if (r.userId == me || admin) IconButton({
                            submit("Review deleted") { send(context, "/rest/v1/place_reviews?id=eq.${r.id}", method = "DELETE") }
                        }, enabled = !busy) { Icon(Lucide.Trash2, "Delete review", Modifier.size(18.dp)) }
                    }
                    if (r.body.isNotEmpty()) Text(r.body)
                }
            }
        }
        Button({ rating = mine?.rating ?: 0; text = mine?.body.orEmpty(); writing = true }, Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Lucide.Pencil, null, Modifier.size(18.dp))
            Text(if (mine == null) "  Write a review" else "  Edit your review")
        }
        TextButton({ text = ""; reporting = true }, Modifier.fillMaxWidth()) { Text("Report wrong information") }
    }

    if (writing) AlertDialog(
        onDismissRequest = { if (!busy) writing = false },
        title = { Text("Your review") },
        text = {
            Column {
                Stars(rating) { rating = it }
                OutlinedTextField(text, { text = it.take(500) }, label = { Text("What was it like?") }, minLines = 3)
            }
        },
        confirmButton = {
            TextButton({
                submit("Review posted") {
                    val body = JSONObject().put("place_id", placeId).put("author", author).put("rating", rating).put("body", text.trim())
                    send(context, "/rest/v1/place_reviews?on_conflict=place_id,user_id", body.toString(),
                        prefer = "resolution=merge-duplicates,return=minimal")
                }
            }, enabled = !busy && rating > 0) { Text("Post") }
        },
        dismissButton = { TextButton({ writing = false }, enabled = !busy) { Text("Cancel") } },
    )
    if (reporting) AlertDialog(
        onDismissRequest = { if (!busy) reporting = false },
        title = { Text("What's wrong?") },
        text = { OutlinedTextField(text, { text = it.take(300) }, minLines = 3) },
        confirmButton = {
            TextButton({
                submit("Thanks, an admin will check it") {
                    send(context, "/rest/v1/place_reports",
                        JSONObject().put("place_id", placeId).put("reason", text.trim()).toString())
                }
            }, enabled = !busy && text.trim().length >= 5) { Text("Send") }
        },
        dismissButton = { TextButton({ reporting = false }, enabled = !busy) { Text("Cancel") } },
    )
}

// Admin inbox for reports, shown in Profile
@Composable
fun Reports() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
    var status by remember { mutableStateOf("Loading reports...") }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        try {
            val a = JSONArray(send(context, "/rest/v1/place_reports?select=id,reason,places(name)&order=created_at.desc&limit=30"))
            reports = List(a.length()) {
                val o = a.getJSONObject(it)
                Triple(o.getString("id"), o.optJSONObject("places")?.optString("name").orEmpty(), o.getString("reason"))
            }
            status = if (reports.isEmpty()) "No open reports." else ""
        } catch (_: IOException) {
            status = "Couldn't load reports."
        } catch (_: JSONException) {
            status = "Couldn't read reports."
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Reports", style = MaterialTheme.typography.headlineSmall)
        if (status.isNotEmpty()) Text(status, color = Muted)
        reports.forEach { (id, place, reason) ->
            Surface(shape = RoundedCornerShape(18.dp), color = Card, contentColor = Ink) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(place, style = MaterialTheme.typography.titleMedium)
                        Text(reason)
                    }
                    IconButton({
                        scope.launch {
                            try {
                                send(context, "/rest/v1/place_reports?id=eq.$id", method = "DELETE")
                                reload++
                            } catch (e: IOException) {
                                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Icon(Lucide.Check, "Mark resolved") }
                }
            }
        }
    }
}
