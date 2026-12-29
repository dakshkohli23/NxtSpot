package com.nxtspot.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

val cities = listOf("Ghaziabad", "Noida", "Delhi")

private val intro = listOf(
    "Discover your city" to "Places worth visiting in Ghaziabad, Noida and Delhi.",
    "Find hidden gems" to "Quiet cafés, gardens and corners that locals recommend.",
    "Save and share places" to "Keep a list for weekends, dates and days out with friends.",
)

@Composable
fun Onboarding(onCity: (String) -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (page < intro.size) {
            Text(intro[page].first, style = MaterialTheme.typography.displaySmall)
            Text(intro[page].second, Modifier.padding(top = 12.dp, bottom = 40.dp), color = Muted)
            Button({ page++ }, Modifier.fillMaxWidth().height(54.dp)) { Text("Continue") }
        } else {
            Text("Choose your city", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(28.dp))
            cities.forEach {
                OutlinedButton({ onCity(it) }, Modifier.fillMaxWidth().padding(bottom = 8.dp).height(54.dp)) { Text(it) }
            }
        }
    }
}

private enum class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val empty: String) {
    Explore("Explore", Icons.Outlined.Home, "No places listed yet. Verified places will appear here."),
    Map("Map", Icons.Outlined.Place, "The map is not built yet."),
    Add("Add", Icons.Outlined.Add, "Adding places is not available yet."),
    Saved("Saved", Icons.Outlined.FavoriteBorder, "Saving places is not available yet."),
    Profile("Profile", Icons.Outlined.Person, "Sign-in is not available yet."),
}

@Composable
fun Home(city: String, onCity: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.Explore) }
    Scaffold(
        bottomBar = {
            Surface(
                Modifier.navigationBarsPadding().padding(16.dp),
                shape = MaterialTheme.shapes.extraLarge,
                shadowElevation = 6.dp,
            ) {
                NavigationBar(containerColor = Ivory, windowInsets = WindowInsets(0)) {
                    Tab.entries.forEach {
                        NavigationBarItem(tab == it, { tab = it }, { Icon(it.icon, null) }, label = { Text(it.label) })
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(24.dp)) {
            if (tab == Tab.Explore) {
                Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cities.forEach { FilterChip(it == city, { onCity(it) }, { Text(it) }) }
                }
                Spacer(Modifier.height(32.dp))
                Text("Explore $city", style = MaterialTheme.typography.displaySmall)
            } else {
                Text(tab.label, style = MaterialTheme.typography.displaySmall)
            }
            if (tab == Tab.Profile) ProfileScreen(city)
            else Text(tab.empty, Modifier.padding(top = 16.dp), color = Muted)
        }
    }
}
