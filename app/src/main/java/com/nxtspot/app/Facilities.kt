package com.nxtspot.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.*

private val facilityIcons by lazy {
    listOf("Parking" to Lucide.Car, "WiFi" to Lucide.Wifi, "Washroom" to Lucide.Droplets, "Outdoor seating" to Lucide.TreePine,
        "AC" to Lucide.Snowflake, "Wheelchair access" to Lucide.Accessibility, "Family friendly" to Lucide.Users,
        "Card / UPI" to Lucide.CreditCard)
}

// Stored as comma separated names
private fun split(text: String) = text.split(",").filter { it.isNotEmpty() }.toSet()

@Composable
fun FacilityPicker(selected: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val chosen = split(selected)
    Column(modifier) {
        Text("Facilities (tick only what you've checked)", style = MaterialTheme.typography.titleMedium)
        facilityIcons.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (name, icon) ->
                    FilterChip(name in chosen, {
                        onChange((if (name in chosen) chosen - name else chosen + name).joinToString(","))
                    }, { Text(name) }, shape = CircleShape, leadingIcon = { Icon(icon, null, Modifier.size(16.dp)) })
                }
            }
        }
    }
}

@Composable
fun FacilityList(facilities: String) {
    val chosen = split(facilities)
    if (chosen.isEmpty()) {
        Text("Not listed yet.", color = Muted)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        facilityIcons.filter { it.first in chosen }.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (name, icon) ->
                    Surface(Modifier.weight(1f), shape = RoundedCornerShape(18.dp), color = Card, contentColor = Ink) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, Modifier.size(20.dp))
                            Text(name, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
