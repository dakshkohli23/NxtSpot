package com.nxtspot.app

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import android.content.Context
import android.widget.Toast
import com.composables.icons.lucide.*
import java.io.IOException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

// The display name is kept on the account, with a copy on the phone
suspend fun loadName(context: Context) {
    try {
        val user = JSONObject(send(context, "/auth/v1/user"))
        val name = user.optJSONObject("user_metadata")?.optString("username").orEmpty()
        if (name.isNotEmpty()) context.authStore.edit { it[NAME] = name }
    } catch (_: IOException) {
    } catch (_: JSONException) {
    }
}

@Composable
private fun Tile(icon: ImageVector, title: String, tint: Long, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick, modifier.height(96.dp), shape = RoundedCornerShape(22.dp), color = Color(tint), contentColor = PastelInk) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }

@Composable
fun Profile(city: String, name: String, email: String, onBack: () -> Unit, onFavs: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var admin by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var addingEvent by remember { mutableStateOf(false) }
    var addingOffer by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var erasing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(name) }
    val favs by remember { context.savedStore.data.map { it[SAVED]?.size ?: 0 } }.collectAsState(0)
    val visits by remember { context.savedStore.data.map { it[VISITED]?.size ?: 0 } }.collectAsState(0)
    LaunchedEffect(Unit) { admin = isAdmin(context) }

    val points = visits * 10 + favs * 2
    val (level, next) = when {
        points < 30 -> "New Explorer" to 30
        points < 100 -> "Local Explorer" to 100
        points < 250 -> "City Explorer" to 250
        else -> "Local Expert" to points.coerceAtLeast(1)
    }
    val progress by animateFloatAsState(points.toFloat() / next, tween(900), label = "points")

    Column(Modifier.fillMaxSize().background(Ivory).verticalScroll(rememberScrollState()).animateContentSize()) {
        Column(Modifier.fillMaxWidth()
            .background(Color(0xFF0D1522), RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .statusBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onBack, Modifier.align(Alignment.Start)) { Icon(Lucide.ArrowLeft, "Back", tint = Color.White) }
            Surface(Modifier.size(80.dp), shape = CircleShape, color = Color(0xFF3DFCB0), contentColor = PastelInk) {
                Box(contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), style = MaterialTheme.typography.displaySmall) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                IconButton({ draft = name; renaming = true }) { Icon(Lucide.Pencil, "Change name", Modifier.size(18.dp), Color.White) }
            }
            Text(email, color = Color(0xAAFFFFFF))
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Points" to points, "Visited" to visits, "Favs" to favs).forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$value", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                        Text(label, color = Color(0xAAFFFFFF))
                    }
                }
            }
        }
        Column(Modifier.padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Trophy, null)
                Text("  $level", style = MaterialTheme.typography.titleMedium)
            }
            LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(8.dp))
            Text("10 points per visit, 2 per fav. Stored on this phone.", color = Muted, style = MaterialTheme.typography.bodySmall)
            BadgeRow()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(Lucide.Heart, "My favs", 0xFFFCE4EC, Modifier.weight(1f), onFavs)
                if (admin) Tile(Lucide.Plus, "Add listing", 0xFFE1F3E3, Modifier.weight(1f)) { adding = true }
            }
            if (admin) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(Lucide.Calendar, "Add event", 0xFFE3EEF9, Modifier.weight(1f)) { addingEvent = true }
                Tile(Lucide.Tag, "Add offer", 0xFFFFF0DB, Modifier.weight(1f)) { addingOffer = true }
            }
            if (admin) WelcomePhotoButton()
            if (admin) Reports()
            OutlinedButton({ choosing = true }, Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Lucide.Heart, null, Modifier.size(18.dp))
                Text("  My interests")
            }
            HelpButton()
            ThemeChoice()
            NotificationSwitch()
            Updates(showButton = true)
            OutlinedButton({ scope.launch { signOut(context) } }, Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Lucide.LogOut, null, Modifier.size(18.dp))
                Text("  Sign out")
            }
            TextButton({ erasing = true }, Modifier.fillMaxWidth()) { Text("Delete my account", color = Color(0xFFC62828)) }
            Text("Version ${BuildConfig.VERSION_NAME}", color = Muted)
        }
    }
    if (erasing) AlertDialog(
        onDismissRequest = { erasing = false },
        title = { Text("Delete your account?") },
        text = { Text("Your account, profile, reviews and reports are removed permanently.") },
        confirmButton = {
            TextButton({
                erasing = false
                scope.launch {
                    try {
                        send(context, "/rest/v1/rpc/delete_my_account", "{}")
                        context.savedStore.edit { it.clear() }
                        context.authStore.edit { it.clear() }
                        Toast.makeText(context, "Account deleted", Toast.LENGTH_LONG).show()
                    } catch (e: IOException) {
                        Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                    }
                }
            }) { Text("Delete", color = Color(0xFFC62828)) }
        },
        dismissButton = { TextButton({ erasing = false }) { Text("Cancel") } },
    )
    if (choosing) InterestsDialog { choosing = false }
    if (adding) AddListing(city) { adding = false }
    if (addingEvent) AddEvent(city) { addingEvent = false }
    if (addingOffer) AddOffer(city) { addingOffer = false }
    if (renaming) AlertDialog(
        onDismissRequest = { renaming = false },
        title = { Text("Your name") },
        text = { OutlinedTextField(draft, { draft = it.take(24) }, singleLine = true) },
        confirmButton = {
            TextButton({
                scope.launch {
                    try {
                        val body = JSONObject().put("data", JSONObject().put("username", draft.trim()))
                        send(context, "/auth/v1/user", body.toString(), "PUT")
                        context.authStore.edit { it[NAME] = draft.trim() }
                        renaming = false
                    } catch (e: IOException) {
                        Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                    }
                }
            }, enabled = draft.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton({ renaming = false }) { Text("Cancel") } },
    )
}
