package com.nxtspot.app

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

val cities = listOf("Ghaziabad", "Noida", "Delhi")
private val Blue = Color(0xFF7D7AAE)

private val intro = listOf(
    "Discover your city" to "Places worth visiting in Ghaziabad, Noida and Delhi.",
    "Find hidden gems" to "Quiet cafés, gardens and corners that locals recommend.",
    "Save and share places" to "Keep a list for weekends, dates and days out with friends.",
)

// Original artwork drawn in code: skyline, garden arch, saved cards
@Composable
private fun Art(page: Int, modifier: Modifier) = Canvas(modifier) {
    val w = size.width
    val h = size.height
    fun box(x: Float, y: Float, bw: Float, bh: Float, c: Color, r: Float = 0.03f) =
        drawRoundRect(c, Offset(w * x, h * y), Size(w * bw, h * bh), CornerRadius(w * r))
    fun dot(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, w * r, Offset(w * x, h * y))
    when (page) {
        0 -> {
            dot(.72f, .24f, .11f, Color.White)
            box(.08f, .52f, .18f, .36f, Blue)
            box(.29f, .34f, .2f, .54f, Ink)
            box(.52f, .58f, .16f, .3f, Blue)
            box(.71f, .46f, .2f, .42f, Ink)
            dot(.39f, .2f, .08f, Ink)
            dot(.39f, .2f, .03f, Ivory)
        }
        1 -> {
            box(.24f, .14f, .52f, .76f, Ink, .26f)
            box(.31f, .21f, .38f, .69f, Ivory, .19f)
            dot(.5f, .42f, .08f, Blue)
            dot(.18f, .76f, .13f, Blue)
            dot(.82f, .72f, .16f, Blue)
            box(.47f, .6f, .06f, .3f, Ink)
            dot(.5f, .6f, .1f, Ink)
        }
        else -> {
            box(.14f, .12f, .56f, .5f, Blue, .06f)
            box(.3f, .34f, .56f, .54f, Color.White, .06f)
            box(.36f, .4f, .44f, .26f, Lavender)
            box(.36f, .72f, .3f, .03f, Ink)
            box(.36f, .8f, .2f, .03f, Blue)
            dot(.82f, .34f, .09f, Ink)
            dot(.82f, .34f, .03f, Ivory)
        }
    }
}

@Composable
fun Onboarding(onDone: () -> Unit) {
    val pager = rememberPagerState { intro.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = 24.dp)) {
        TextButton(onDone, Modifier.align(Alignment.End).padding(end = 12.dp)) { Text("Skip") }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalArrangement = Arrangement.Bottom) {
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Lavender),
                    contentAlignment = Alignment.Center) {
                    Art(page, Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
                        val off = pager.currentPage - page + pager.currentPageOffsetFraction
                        translationX = off * size.width * 0.35f
                        alpha = 1f - kotlin.math.abs(off).coerceIn(0f, 1f) * 0.6f
                    })
                }
                Text(intro[page].first, Modifier.padding(top = 28.dp), style = MaterialTheme.typography.displaySmall)
                Text(intro[page].second, Modifier.padding(top = 10.dp).heightIn(min = 48.dp), color = Muted)
            }
        }
        Row(Modifier.align(Alignment.CenterHorizontally).padding(20.dp)) {
            repeat(intro.size) {
                val width by animateDpAsState(if (it == pager.currentPage) 24.dp else 8.dp, label = "dot")
                Box(Modifier.padding(3.dp).size(width, 8.dp).clip(CircleShape).background(Ink))
            }
        }
        Button({
            if (pager.currentPage == intro.lastIndex) onDone()
            else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }, Modifier.fillMaxWidth().padding(horizontal = 28.dp).height(54.dp)) {
            Text(if (pager.currentPage == intro.lastIndex) "Get started" else "Next")
        }
    }
}

@Composable
fun CityPicker(onCity: (String) -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp), verticalArrangement = Arrangement.Center) {
        Text("Choose your city", Modifier.padding(bottom = 24.dp), style = MaterialTheme.typography.displaySmall)
        cities.forEach {
            OutlinedButton({ onCity(it) }, Modifier.fillMaxWidth().padding(bottom = 8.dp).height(54.dp)) { Text(it) }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Explore("Explore", Icons.Outlined.Home),
    Map("Map", Icons.Outlined.Place),
    Add("Add", Icons.Outlined.Add),
    Saved("Saved", Icons.Outlined.FavoriteBorder),
    Profile("Profile", Icons.Outlined.Person),
}

@Composable
fun Home(city: String, email: String, onCity: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.Explore) }
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Scaffold(
        bottomBar = {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = Color.White, shadowElevation = 8.dp) {
                    Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Tab.entries.forEach {
                            val on = tab == it
                            Surface({ tab = it }, shape = CircleShape, color = if (on) Ink else Color.White,
                                contentColor = if (on) Color.White else Ink) {
                                Row(Modifier.height(48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(it.icon, it.label)
                                    if (on) Text(it.label, Modifier.padding(start = 6.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Lavender, Ivory), endY = 900f))
            .padding(pad).padding(horizontal = 20.dp, vertical = 8.dp)) {
            Updates(showButton = false)
            if (tab == Tab.Explore || tab == Tab.Saved) {
                Box {
                    TextButton({ menu = true }) {
                        Icon(Icons.Outlined.LocationOn, null)
                        Text(city, Modifier.padding(horizontal = 6.dp))
                        Icon(Icons.Outlined.ArrowDropDown, "Change city")
                    }
                    DropdownMenu(menu, { menu = false }) {
                        cities.forEach {
                            DropdownMenuItem(text = { Text(it) }, onClick = { onCity(it); menu = false })
                        }
                    }
                }
            }
            Text(when (tab) {
                Tab.Explore -> "Where to in $city?"
                Tab.Saved -> "Your saved places"
                else -> tab.label
            }, style = MaterialTheme.typography.displaySmall)
            when (tab) {
                Tab.Explore -> PlacesList(city)
                Tab.Saved -> PlacesList(city, savedOnly = true)
                Tab.Add -> AdminScreen(city)
                Tab.Map -> Text("The map is not built yet.", Modifier.padding(top = 16.dp), color = Muted)
                Tab.Profile -> {
                    Text("Signed in as $email", Modifier.padding(vertical = 16.dp))
                    OutlinedButton({ scope.launch { signOut(context) } }) { Text("Sign out") }
                    Text("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(vertical = 16.dp), color = Muted)
                    Updates(showButton = true)
                }
            }
        }
    }
}
