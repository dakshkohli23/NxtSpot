package com.nxtspot.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.*
import java.io.IOException
import org.json.JSONException
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

fun cityCenter(city: String) = when (city) {
    "Ghaziabad" -> GeoPoint(28.6692, 77.4538)
    "Noida" -> GeoPoint(28.5355, 77.3910)
    else -> GeoPoint(28.6139, 77.2090)
}

private fun newMap(context: Context, center: GeoPoint, zoom: Double): MapView {
    Configuration.getInstance().userAgentValue = context.packageName
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        controller.setZoom(zoom)
        controller.setCenter(center)
    }
}

@Composable
private fun Credit(modifier: Modifier) = Surface(modifier, color = Color(0xCCFFFFFF)) {
    Text("© OpenStreetMap contributors", Modifier.padding(4.dp), style = MaterialTheme.typography.bodySmall)
}

@Composable
fun MapScreen(city: String) {
    val context = LocalContext.current
    var places by remember(city) { mutableStateOf<List<Place>>(emptyList()) }
    var message by remember(city) { mutableStateOf("Loading places...") }
    var category by remember(city) { mutableStateOf("") }
    var selected by remember(city) { mutableStateOf<Place?>(null) }

    LaunchedEffect(city) {
        try {
            places = fetch(city).filter { it.lat != null && it.lng != null }
            message = if (places.isEmpty()) "No places in $city have a map location yet." else ""
        } catch (_: IOException) {
            message = "Couldn't load places."
        } catch (_: JSONException) {
            message = "Couldn't read the places list."
        }
    }
    val shown = places.filter { category.isEmpty() || sameCategory(it.category, category) }

    Box(Modifier.fillMaxSize()) {
        key(city) {
            AndroidView(
                factory = { newMap(it, cityCenter(city), 12.0) },
                modifier = Modifier.fillMaxSize().clipToBounds(),
                update = { map ->
                    map.overlays.clear()
                    shown.forEach { p ->
                        val marker = Marker(map)
                        marker.position = GeoPoint(p.lat!!, p.lng!!)
                        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        marker.title = p.name
                        marker.setOnMarkerClickListener { _, _ -> selected = p; true }
                        map.overlays.add(marker)
                    }
                    map.invalidate()
                },
                onRelease = { it.onDetach() },
            )
        }
        Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { c ->
                    ElevatedFilterChip(category == c.name,
                        { category = if (category == c.name) "" else c.name; selected = null },
                        { Text(c.name) }, leadingIcon = { Icon(c.icon, null, Modifier.size(16.dp)) })
                }
            }
            if (message.isNotEmpty()) Surface(Modifier.padding(12.dp), shape = RoundedCornerShape(16.dp)) {
                Text(message, Modifier.padding(14.dp))
            }
        }
        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 100.dp)) {
            selected?.let { p ->
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), shadowElevation = 8.dp) {
                    Column(Modifier.padding(18.dp)) {
                        Text(p.name, style = MaterialTheme.typography.headlineSmall)
                        Text(listOf(p.category, p.locality).filter { it.isNotEmpty() }.joinToString(", "), color = Muted)
                        Button({ directions(context, p, city) }, Modifier.fillMaxWidth().padding(top = 10.dp)) {
                            Icon(Lucide.Navigation, null, Modifier.size(18.dp))
                            Text("  Get directions")
                        }
                    }
                }
            }
            Credit(Modifier.padding(top = 6.dp))
        }
    }
}

// Move the map until the pin sits on the place, then confirm
@Composable
fun LocationPicker(start: GeoPoint, onClose: () -> Unit, onPick: (Double, Double) -> Unit) {
    var map by remember { mutableStateOf<MapView?>(null) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Box {
                AndroidView(factory = { c -> newMap(c, start, 16.0).also { map = it } },
                    modifier = Modifier.fillMaxSize().clipToBounds(), onRelease = { it.onDetach() })
                Icon(Lucide.MapPin, null, Modifier.align(Alignment.Center).offset(y = (-22).dp).size(44.dp), Color(0xFFE0435C))
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) {
                    Button({
                        map?.mapCenter?.let { onPick(it.latitude, it.longitude) }
                    }, Modifier.fillMaxWidth().height(54.dp)) { Text("Use this spot") }
                    TextButton(onClose, Modifier.fillMaxWidth()) { Text("Cancel") }
                    Credit(Modifier)
                }
            }
        }
    }
}
