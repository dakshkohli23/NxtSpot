package com.nxtspot.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.composables.icons.lucide.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val INTERESTS = stringSetPreferencesKey("interests")

@Composable
fun rememberInterests(): Set<String> {
    val context = LocalContext.current
    val interests by remember { context.savedStore.data.map { it[INTERESTS] ?: emptySet() } }.collectAsState(emptySet())
    return interests
}

// Places in liked categories that haven't been visited yet
fun forYou(places: List<Place>, interests: Set<String>, visited: Set<String>) =
    places.filter { p -> p.id !in visited && interests.any { sameCategory(it, p.category) } }.take(8)

@Composable
fun InterestsDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val interests = rememberInterests()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("What do you like?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                categories.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(c.name in interests, { on ->
                            scope.launch {
                                context.savedStore.edit {
                                    val now = it[INTERESTS] ?: emptySet()
                                    it[INTERESTS] = if (on) now + c.name else now - c.name
                                }
                            }
                        })
                        Icon(c.icon, null, Modifier.size(18.dp))
                        Text(c.name, Modifier.padding(start = 10.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
    )
}

@Composable
fun InterestsPrompt(modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Lavender) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Heart, null)
            Text("Tell us what you like to get picks for you", Modifier.weight(1f).padding(horizontal = 14.dp))
            Icon(Lucide.ArrowRight, null)
        }
    }
}
