package com.nxtspot.app

import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.launch

private val Context.store by preferencesDataStore("settings")
private val CITY = stringPreferencesKey("city")
private val INTRO = booleanPreferencesKey("intro_seen")

class MainActivity : ComponentActivity() {
    private var resetToken by mutableStateOf<String?>(null)

    // Reads nxtspot://reset#access_token=...&type=recovery
    private fun readLink(intent: Intent?) {
        val link = intent?.data ?: return
        if (link.scheme != "nxtspot" || link.host != "reset") return
        val parts = link.fragment.orEmpty().split("&").associate { it.substringBefore("=") to it.substringAfter("=", "") }
        if (parts["type"] == "recovery") resetToken = parts["access_token"]
        else Toast.makeText(this, "That reset link has expired. Request a new one.", Toast.LENGTH_LONG).show()
        intent.data = null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readLink(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readLink(intent)
        setContent {
            NxtTheme {
                Surface(Modifier.fillMaxSize()) { App() }
                resetToken?.let { token -> NewPassword(token) { resetToken = null } }
            }
        }
    }

    @Composable
    private fun App() {
        val scope = rememberCoroutineScope()
        var started by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        val prefs by remember { store.data }.collectAsState(initial = null)
        val auth by remember { authStore.data }.collectAsState(initial = null)
        LaunchedEffect(Unit) { refreshSession(this@MainActivity) }

        val p = prefs ?: return
        val a = auth ?: return
        val city = p[CITY]
        val choose: (String) -> Unit = { c -> scope.launch { store.edit { it[CITY] = c } } }

        LaunchedEffect(a[ACCESS], city) {
            val token = a[ACCESS] ?: return@LaunchedEffect
            val id = a[USER] ?: return@LaunchedEffect
            if (city != null) {
                try { saveCity(token, id, city) } catch (_: ApiError) {} catch (_: IOException) {}
            }
        }

        when {
            a[REFRESH] == null && !started -> Onboarding { started = true }
            a[REFRESH] == null -> AuthScreen()
            city == null -> CityPicker(choose)
            else -> {
                NotificationSetup(city)
                Home(city, a[EMAIL].orEmpty(), choose)
            }
        }
    }
}
