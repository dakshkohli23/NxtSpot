package com.nxtspot.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.store by preferencesDataStore("settings")
private val CITY = stringPreferencesKey("city")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NxtTheme {
                val scope = rememberCoroutineScope()
                // null = still loading, "" = not chosen yet
                val saved = remember { store.data.map { it[CITY] ?: "" } }
                val city by saved.collectAsState(initial = null)
                val choose: (String) -> Unit = { c -> scope.launch { store.edit { it[CITY] = c } } }
                when (val c = city) {
                    null -> Unit
                    "" -> Onboarding(choose)
                    else -> Home(c, choose)
                }
            }
        }
    }
}
