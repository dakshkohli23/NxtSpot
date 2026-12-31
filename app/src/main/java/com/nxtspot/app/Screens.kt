package com.nxtspot.app

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import coil.compose.AsyncImage
import androidx.compose.foundation.Image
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

// Drawn mountains and lake, shown until a welcome photo is uploaded
@Composable
private fun Mountains(modifier: Modifier) = Canvas(modifier) {
    val w = size.width
    val h = size.height
    fun shape(color: Long, vararg points: Pair<Float, Float>) {
        val path = androidx.compose.ui.graphics.Path()
        points.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x * w, y * h) else path.lineTo(x * w, y * h) }
        path.close()
        drawPath(path, Color(color))
    }
    drawRect(Color(0xFFD4E4F7))
    shape(0xFF8FA9C4, 0f to .58f, .24f to .38f, .4f to .52f, .66f to .34f, 1f to .56f, 1f to .7f, 0f to .7f)
    shape(0xFFFFFFFF, .24f to .38f, .31f to .44f, .25f to .43f, .19f to .42f)
    shape(0xFFFFFFFF, .66f to .34f, .76f to .41f, .68f to .40f, .59f to .39f)
    shape(0xFF24485A, 0f to .6f, .2f to .57f, .45f to .66f, .8f to .58f, 1f to .62f, 1f to .72f, 0f to .72f)
    shape(0xFF2F6E85, 0f to .68f, 1f to .68f, 1f to 1f, 0f to 1f)
    shape(0xFF26333C, .3f to 1f, .55f to .76f, .62f to .8f, .9f to 1f)
}

@Composable
fun Onboarding(onDone: () -> Unit) {
    val dark = Color(0xFF14181F)
    Box(Modifier.fillMaxSize()) {
        Mountains(Modifier.fillMaxSize())
        // A photo placed at res/drawable-nodpi/welcome.jpg ships inside the app
        val context = LocalContext.current
        val bundled = remember { context.resources.getIdentifier("welcome", "drawable", context.packageName) }
        if (bundled != 0) Image(painterResource(bundled), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        AsyncImage("${BuildConfig.SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/photos/welcome.jpg?v=$heroVersion",
            null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.55f).background(
            Brush.verticalGradient(listOf(Color(0xFFD4E4F7), Color(0xD9D4E4F7), Color.Transparent))))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.height(24.dp))
            Icon(painterResource(R.drawable.ic_mark), null, Modifier.size(84.dp), dark)
            Text("nxtspot.", color = dark, style = MaterialTheme.typography.displaySmall)
            Text("Discover your city. Cafés, temples, markets and hidden gems.\nYour next spot is just around the corner.",
                color = dark, textAlign = TextAlign.Center)
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Lucide.MapPin to "Places", Lucide.Calendar to "Events", Lucide.Tag to "Offers", Lucide.Route to "Outings")
                    .forEach { (icon, label) ->
                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0x8014181F), contentColor = Color.White) {
                            Column(Modifier.size(72.dp, 56.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center) {
                                Icon(icon, null, Modifier.size(20.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
            }
            Button(onDone, Modifier.width(224.dp).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = dark)) {
                Text("Get Started", style = MaterialTheme.typography.titleMedium)
            }
            Text("Ghaziabad · Noida · Delhi", color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun CityPicker(onCity: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        DarkHeader("Choose your city", "You can change it any time.")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("Ghaziabad", Lucide.Store, 0xFFFFF0DB), Triple("Noida", Lucide.TreePine, 0xFFE1F3E3),
                Triple("Delhi", Lucide.Landmark, 0xFFE7E5FB)).forEach { (name, icon, tint) ->
                Surface({ onCity(name) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = Color(tint), contentColor = PastelInk) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(34.dp))
                        Text(name, Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.headlineSmall)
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
            Surface(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(8.dp),
                shape = CircleShape, color = Card, shadowElevation = 10.dp) {
                Row(Modifier.padding(4.dp)) {
                    Tab.entries.forEach {
                        val on = tab == it
                        Surface({ tab = it }, shape = CircleShape, color = if (on) Ink else Card,
                            contentColor = if (on) OnInk else Ink) {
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
