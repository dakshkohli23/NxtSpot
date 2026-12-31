package com.nxtspot.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.composables.icons.lucide.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val LISTS = stringPreferencesKey("lists")

// Stored as {"Date night": ["place-id", ...]}
private fun parse(text: String?): Map<String, Set<String>> = try {
    val json = JSONObject(text ?: "{}")
    json.keys().asSequence().associateWith { name ->
        val a = json.getJSONArray(name)
        List(a.length()) { a.getString(it) }.toSet()
    }
} catch (_: JSONException) {
    emptyMap()
}

private suspend fun update(context: Context, change: (MutableMap<String, Set<String>>) -> Unit) {
    context.savedStore.edit { prefs ->
        val lists = parse(prefs[LISTS]).toMutableMap()
        change(lists)
        val json = JSONObject()
        lists.forEach { (name, ids) -> json.put(name, JSONArray(ids.toList())) }
        prefs[LISTS] = json.toString()
    }
}

@Composable
fun rememberLists(): Map<String, Set<String>> {
    val context = LocalContext.current
    val lists by remember { context.savedStore.data.map { parse(it[LISTS]) } }.collectAsState(emptyMap())
    return lists
}

@Composable
fun AddToList(placeId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lists = rememberLists()
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Save to a list") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                lists.forEach { (list, ids) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(placeId in ids, { add ->
                            scope.launch { update(context) { it[list] = if (add) ids + placeId else ids - placeId } }
                        })
                        Text(list)
                    }
                }
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("New list, e.g. Date night") }, singleLine = true)
                TextButton({
                    val list = name.trim()
                    scope.launch { update(context) { it[list] = it[list].orEmpty() + placeId } }
                    name = ""
                }, enabled = name.isNotBlank()) { Text("Create and add") }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
    )
}

// List chips on the Favs tab, with rename, share and delete for the chosen one
@Composable
fun ListBar(lists: Map<String, Set<String>>, selected: String, shareText: String, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected.isEmpty(), { onSelect("") }, { Text("All favs") }, shape = CircleShape)
            lists.forEach { (name, ids) ->
                FilterChip(selected == name, { onSelect(name) }, { Text("$name (${ids.size})") }, shape = CircleShape)
            }
        }
        if (selected.isNotEmpty()) Row {
            IconButton({ draft = selected; renaming = true }) { Icon(Lucide.Pencil, "Rename list") }
            IconButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText)
                context.startActivity(Intent.createChooser(send, "Share list"))
            }) { Icon(Lucide.Share2, "Share list") }
            IconButton({ deleting = true }) { Icon(Lucide.Trash2, "Delete list") }
        }
    }
    if (renaming) AlertDialog(
        onDismissRequest = { renaming = false },
        title = { Text("Rename list") },
        text = { OutlinedTextField(draft, { draft = it.take(30) }, singleLine = true) },
        confirmButton = {
            val to = draft.trim()
            TextButton({
                val from = selected
                scope.launch { update(context) { it[to] = it.remove(from).orEmpty() } }
                onSelect(to)
                renaming = false
            }, enabled = to.isNotEmpty() && to != selected && to !in lists) { Text("Save") }
        },
        dismissButton = { TextButton({ renaming = false }) { Text("Cancel") } },
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete $selected?") },
        text = { Text("The places themselves are not deleted.") },
        confirmButton = {
            TextButton({
                val gone = selected
                scope.launch { update(context) { it.remove(gone) } }
                onSelect("")
                deleting = false
            }) { Text("Delete") }
        },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } },
    )
}
