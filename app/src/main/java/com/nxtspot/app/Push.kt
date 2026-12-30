package com.nxtspot.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val NOTIFY = booleanPreferencesKey("notify")

private fun createChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel("updates", "Events and places", NotificationManager.IMPORTANCE_DEFAULT))
}

class PushService : FirebaseMessagingService() {
    // Topics follow the new token automatically, so there is nothing to store
    override fun onNewToken(token: String) {}

    // Android shows notifications itself in the background; this covers the app being open
    override fun onMessageReceived(message: RemoteMessage) {
        val content = message.notification ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        createChannel(this)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, "updates")
            .setSmallIcon(R.drawable.ic_mark)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(System.currentTimeMillis().toInt(), notification)
    }
}

// Follow "all" and the chosen city, or nothing when switched off
@Composable
fun NotificationSetup(city: String) {
    val context = LocalContext.current
    val enabled by remember { context.savedStore.data.map { it[NOTIFY] ?: true } }.collectAsState(initial = null)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(city, enabled) {
        val on = enabled ?: return@LaunchedEffect
        createChannel(context)
        if (on && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        val messaging = FirebaseMessaging.getInstance()
        if (on) messaging.subscribeToTopic("all") else messaging.unsubscribeFromTopic("all")
        cities.forEach {
            if (on && it == city) messaging.subscribeToTopic("city_$it") else messaging.unsubscribeFromTopic("city_$it")
        }
    }
}

@Composable
fun NotificationSwitch() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by remember { context.savedStore.data.map { it[NOTIFY] ?: true } }.collectAsState(initial = true)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Notifications for events and places", Modifier.weight(1f))
        Switch(enabled, { on -> scope.launch { context.savedStore.edit { it[NOTIFY] = on } } })
    }
}
