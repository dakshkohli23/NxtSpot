package com.nxtspot.app

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// null means the hours are unknown. Closing earlier than opening means it runs past midnight.
fun isOpen(opens: String, closes: String): Boolean? {
    if (opens.isEmpty() || closes.isEmpty()) return null
    val now = SimpleDateFormat("HH:mm", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") }.format(Date())
    return when {
        opens == closes -> true
        opens < closes -> now >= opens && now < closes
        else -> now >= opens || now < closes
    }
}

@Composable
fun TimingFields(
    budget: String, onBudget: (String) -> Unit,
    opens: String, onOpens: (String) -> Unit,
    closes: String, onCloses: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    fun pick(current: String, done: (String) -> Unit) {
        val parts = current.split(":").mapNotNull { it.toIntOrNull() }
        TimePickerDialog(context, { _, h, m -> done(String.format(Locale.US, "%02d:%02d", h, m)) },
            parts.getOrElse(0) { 10 }, parts.getOrElse(1) { 0 }, true).show()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(budget, { v -> onBudget(v.filter { it.isDigit() }.take(6)) }, Modifier.fillMaxWidth(),
            label = { Text("Cost per person in ₹ (optional)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ pick(opens, onOpens) }, Modifier.weight(1f)) { Text(if (opens.isEmpty()) "Opens" else "Opens $opens") }
            OutlinedButton({ pick(closes, onCloses) }, Modifier.weight(1f)) { Text(if (closes.isEmpty()) "Closes" else "Closes $closes") }
        }
        if (opens.isNotEmpty() || closes.isNotEmpty()) TextButton({ onOpens(""); onCloses("") }) { Text("Clear hours") }
    }
}
