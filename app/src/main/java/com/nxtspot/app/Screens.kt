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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.*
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
    Column(Modifier.fillMaxSize()) {
        DarkHeader("Choose your city", "You can change it any time.")
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(Triple("Ghaziabad", Lucide.Store, 0xFFFFF0DB), Triple("Noida", Lucide.TreePine, 0xFFE1F3E3),
                Triple("Delhi", Lucide.Landmark, 0xFFE7E5FB)).forEach { (name, icon, tint) ->
                Surface({ onCity(name) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = Color(tint)) {
                    Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(34.dp))
                        Text(name, Modifier.weight(1f).padding(start = 18.dp), style = MaterialTheme.typography.headlineSmall)
                        Icon(Lucide.ArrowRight, null)
                    }
                }
            }
        }
    }
}

private enum class Tab(val label: String) { Explore("Explore"), Places("Map"), Favs("Favs") }

@Composable
fun Home(city: String, email: String, onCity: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.Explore) }
    var profile by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val stored by remember { context.authStore.data }.collectAsState(initial = null)
    val name = stored?.get(NAME) ?: email.substringBefore('@')
    LaunchedEffect(Unit) { loadName(context) }
    Updates(showButton = false)
    AnimatedContent(profile, label = "profile") { showProfile ->
        if (showProfile) {
            BackHandler { profile = false }
            Profile(city, name, email, { profile = false }) { profile = false; tab = Tab.Favs }
        } else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Lavender, Ivory)))) {
            Crossfade(tab, label = "tab") { current ->
                when (current) {
                    Tab.Explore -> PlacesList(city, false, name, onCity) { profile = true }
                    Tab.Favs -> PlacesList(city, true, name, onCity) { profile = true }
                    Tab.Places -> MapScreen(city)
                }
            }
            Surface(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp),
                shape = CircleShape, color = Color.White, shadowElevation = 10.dp) {
                Row(Modifier.padding(5.dp)) {
                    Tab.entries.forEach {
                        val on = tab == it
                        Surface({ tab = it }, shape = CircleShape, color = if (on) Ink else Color.White,
                            contentColor = if (on) Color.White else Ink) {
                            Column(Modifier.width(88.dp).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(when (it) { Tab.Explore -> Lucide.Globe; Tab.Places -> Lucide.Map; Tab.Favs -> Lucide.Heart },
                                    null, Modifier.size(20.dp))
                                Text(it.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
