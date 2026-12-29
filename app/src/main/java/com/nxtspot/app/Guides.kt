package com.nxtspot.app

import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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
import java.util.UUID
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Guide(val id: String, val title: String, val places: Set<String>)

suspend fun loadGuides(context: android.content.Context, city: String): List<Guide> = try {
    val a = JSONArray(send(context,
        "/rest/v1/guides?select=id,title,guide_places(place_id)&city=eq.$city&order=created_at.desc"))
    List(a.length()) {
        val o = a.getJSONObject(it)
        val p = o.getJSONArray("guide_places")
        Guide(o.getString("id"), o.getString("title"), List(p.length()) { i -> p.getJSONObject(i).getString("place_id") }.toSet())
    }
} catch (_: IOException) {
    emptyList()
} catch (_: JSONException) {
    emptyList()
}

private val tones = listOf(0xFF2E2A4F, 0xFF12463B, 0xFF5A2A27, 0xFF1F3A5F)

@Composable
fun GuideRow(guides: List<Guide>, selected: String, onPick: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(guides) { g ->
            val on = g.id == selected
            Surface({ onPick(if (on) "" else g.id) }, Modifier.size(180.dp, 120.dp), shape = RoundedCornerShape(24.dp),
                color = Color(tones[Math.floorMod(g.title.hashCode(), tones.size)]), contentColor = Color.White) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Icon(if (on) Lucide.X else Lucide.Bookmark, null)
                    Column {
                        Text(g.title, maxLines = 2, style = MaterialTheme.typography.titleMedium)
                        Text("${g.places.size} places", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// Soft pulsing placeholders while places load
@Composable
fun Skeleton() {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(0.4f, 1f,
        infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Box(Modifier.fillMaxWidth().height(96.dp).background(Lavender.copy(alpha = alpha), RoundedCornerShape(22.dp)))
        }
    }
}

// Admin only: tick the guides a place belongs to, or start a new one
@Composable
fun AddToGuide(placeId: String, city: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var guides by remember { mutableStateOf<List<Guide>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(version) { guides = loadGuides(context, city) }

    fun run(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
                version++
            } catch (e: IOException) {
                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }
    suspend fun link(guide: String) {
        send(context, "/rest/v1/guide_places", JSONObject().put("guide_id", guide).put("place_id", placeId).toString())
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Guides in $city") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                guides.forEach { g ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(placeId in g.places, { add ->
                            run {
                                if (add) link(g.id)
                                else send(context, "/rest/v1/guide_places?guide_id=eq.${g.id}&place_id=eq.$placeId", method = "DELETE")
                            }
                        }, enabled = !busy)
                        Text(g.title, Modifier.weight(1f))
                        IconButton({ run { send(context, "/rest/v1/guides?id=eq.${g.id}", method = "DELETE") } }, enabled = !busy) {
                            Icon(Lucide.Trash2, "Delete guide", Modifier.size(18.dp))
                        }
                    }
                }
                OutlinedTextField(title, { title = it.take(40) }, label = { Text("New guide, e.g. Date night") }, singleLine = true)
                TextButton({
                    run {
                        val id = UUID.randomUUID().toString()
                        send(context, "/rest/v1/guides",
                            JSONObject().put("id", id).put("city", city).put("title", title.trim()).toString())
                        link(id)
                        title = ""
                    }
                }, enabled = !busy && title.isNotBlank()) { Text("Create and add") }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
    )
}
