package com.nxtspot.app

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*

private val answers = listOf(
    "How do I save a place?" to "Tap the heart. Open Favs to see your places and lists.",
    "How do I get directions?" to "Open a place and tap Get directions.",
    "Something is wrong on a place" to "Open it, scroll to the end and tap Report wrong information.",
    "Why can't I add places?" to "Listings are added by NxtSpot admins so they can be checked.",
    "How are points earned?" to "10 for each place you mark as visited and 2 for each favourite.",
)

@Composable
fun HelpButton() {
    val context = LocalContext.current
    var show by remember { mutableStateOf(false) }
    OutlinedButton({ show = true }, Modifier.fillMaxWidth().height(48.dp)) {
        Icon(Lucide.Info, null, Modifier.size(16.dp))
        Text("  Help and support")
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Help") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                answers.forEach { (question, answer) ->
                    Column {
                        Text(question, style = MaterialTheme.typography.titleMedium)
                        Text(answer, color = Muted)
                    }
                }
            }
        },
        confirmButton = { TextButton({ show = false }) { Text("Close") } },
        dismissButton = {
            TextButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Discover Ghaziabad, Noida and Delhi with NxtSpot.")
                context.startActivity(Intent.createChooser(send, "Share NxtSpot"))
            }) { Text("Tell a friend") }
        },
    )
}
