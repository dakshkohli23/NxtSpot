package com.nxtspot.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*
import java.io.IOException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Offer(val id: String, val title: String, val place: String, val terms: String, val source: String, val until: String)

suspend fun loadOffers(context: Context, city: String): List<Offer> = try {
    val a = JSONArray(send(context, "/rest/v1/offers?select=id,title,place,terms,source,valid_until" +
        "&city=eq.$city&valid_until=gte.${iso(System.currentTimeMillis(), false)}&order=valid_until&limit=20"))
    List(a.length()) {
        val o = a.getJSONObject(it)
        Offer(o.getString("id"), o.getString("title"), o.getString("place"), o.getString("terms"),
            o.getString("source"), o.getString("valid_until"))
    }
} catch (_: IOException) {
    emptyList()
} catch (_: JSONException) {
    emptyList()
}

@Composable
fun OfferRow(offers: List<Offer>, admin: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<Offer?>(null) }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(offers) { o ->
            Surface({ open = o }, Modifier.size(280.dp, 130.dp), shape = RoundedCornerShape(24.dp), color = Card, contentColor = Ink, shadowElevation = 2.dp) {
                Row {
                    Box(Modifier.width(64.dp).fillMaxHeight().background(Color(0xFFFF8A4C)), contentAlignment = Alignment.Center) {
                        Icon(Lucide.Tag, null, tint = Color.White)
                    }
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(o.title, maxLines = 2, style = MaterialTheme.typography.titleMedium)
                        Text(o.place, maxLines = 1, color = Muted)
                        Text("Until ${pretty(o.until, "d MMM")}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    open?.let { o ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(o.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(o.place, style = MaterialTheme.typography.titleMedium)
                    Text("Valid until ${pretty(o.until, "d MMMM yyyy")}")
                    Text(o.terms)
                    Text("Source: ${o.source}", color = Muted, style = MaterialTheme.typography.bodySmall)
                    Text("Check with the place before you visit.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    if (admin) TextButton({
                        open = null
                        scope.launch {
                            try {
                                send(context, "/rest/v1/offers?id=eq.${o.id}", method = "DELETE")
                                onChanged()
                            } catch (e: IOException) {
                                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("Delete offer", color = Color(0xFFC62828)) }
                }
            },
            confirmButton = { TextButton({ open = null }) { Text("Close") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOffer(currentCity: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf(currentCity) }
    var title by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val dates = rememberDatePickerState()
    val until = dates.selectedDateMillis?.let { iso(it, true) }
    val past = until != null && until < iso(System.currentTimeMillis(), false)
    val ready = !busy && !past && until != null && listOf(title, place, terms, source).all { it.isNotBlank() }

    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("New offer") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cities.forEach { FilterChip(city == it, { city = it }, { Text(it) }) }
                OutlinedTextField(title, { title = it.take(60) }, label = { Text("Offer, e.g. 20% off coffee") })
                OutlinedTextField(place, { place = it.take(80) }, label = { Text("Place name") }, singleLine = true)
                OutlinedTextField(terms, { terms = it.take(500) }, label = { Text("Terms") }, minLines = 3)
                OutlinedTextField(source, { source = it.take(120) }, label = { Text("Source, e.g. told by the owner") })
                OutlinedButton({ picking = true }) {
                    Text(until?.let { "Valid until ${pretty(it, "d MMM yyyy")}" } ?: "Choose end date")
                }
                if (past) Text("Pick today or a later date.", color = Color(0xFFC62828))
            }
        },
        confirmButton = {
            TextButton({
                busy = true
                scope.launch {
                    try {
                        val body = JSONObject().put("city", city).put("title", title.trim()).put("place", place.trim())
                            .put("terms", terms.trim()).put("source", source.trim()).put("valid_until", until)
                        send(context, "/rest/v1/offers", body.toString())
                        Toast.makeText(context, "Offer published", Toast.LENGTH_SHORT).show()
                        onClose()
                    } catch (e: IOException) {
                        Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                    }
                    busy = false
                }
            }, enabled = ready) { Text("Publish") }
        },
        dismissButton = { TextButton(onClose, enabled = !busy) { Text("Cancel") } },
    )
    if (picking) DatePickerDialog(
        onDismissRequest = { picking = false },
        confirmButton = { TextButton({ picking = false }) { Text("OK") } },
    ) { DatePicker(dates) }
}
