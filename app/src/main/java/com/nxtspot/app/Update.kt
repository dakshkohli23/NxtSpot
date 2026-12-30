package com.nxtspot.app

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import org.json.JSONException
import org.json.JSONObject

private const val APK = "application/vnd.android.package-archive"
private data class Release(val build: Int, val url: String)

private suspend fun latest(): Release = withContext(Dispatchers.IO) {
    val c = URL("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest")
        .openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 15000
        c.readTimeout = 15000
        if (c.responseCode != 200) throw IOException("GitHub said ${c.responseCode}")
        val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        Release(
            json.getString("tag_name").substringAfterLast('.').toInt(),
            json.getJSONArray("assets").getJSONObject(0).getString("browser_download_url"),
        )
    } finally {
        c.disconnect()
    }
}

// Android always asks the person to confirm the install
private suspend fun install(context: Context, release: Release) {
    if (!context.packageManager.canRequestPackageInstalls()) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")))
        throw IOException("Allow installs for NxtSpot, then tap Update again.")
    }
    val manager = context.getSystemService(DownloadManager::class.java)
    val id = manager.enqueue(DownloadManager.Request(Uri.parse(release.url))
        .setTitle("NxtSpot update")
        .setMimeType(APK)
        .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "NxtSpot-${release.build}.apk"))
    while (true) {
        delay(700)
        val status = manager.query(DownloadManager.Query().setFilterById(id)).use {
            if (it.moveToFirst()) it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            else DownloadManager.STATUS_FAILED
        }
        if (status == DownloadManager.STATUS_SUCCESSFUL) break
        if (status == DownloadManager.STATUS_FAILED) throw IOException("Download failed. Try again.")
    }
    context.startActivity(Intent(Intent.ACTION_VIEW)
        .setDataAndType(manager.getUriForDownloadedFile(id), APK)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun Updates(showButton: Boolean) {
    if (BuildConfig.STORE) return // Google Play handles updates
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<Release?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    suspend fun check() {
        message = "Checking..."
        try {
            val r = latest()
            found = if (r.build > BuildConfig.VERSION_CODE) r else null
            message = if (found == null) "You have the latest version." else ""
        } catch (e: IOException) {
            message = "Couldn't check for updates."
        } catch (e: JSONException) {
            message = "Couldn't read the latest release."
        } catch (e: NumberFormatException) {
            message = "Couldn't read the latest version number."
        }
    }

    if (!showButton) LaunchedEffect(Unit) { check() }
    if (showButton) {
        OutlinedButton({ scope.launch { check() } }) { Text("Check for updates") }
        if (found == null) Text(message)
    }
    found?.let { release ->
        AlertDialog(
            onDismissRequest = { if (!busy) found = null },
            title = { Text("Update available") },
            text = { Text(message.ifEmpty { "Build ${release.build} is ready to install." }) },
            confirmButton = {
                TextButton({
                    busy = true
                    message = "Downloading..."
                    scope.launch {
                        try {
                            install(context, release)
                            message = ""
                        } catch (e: IOException) {
                            message = e.message.orEmpty()
                        }
                        busy = false
                    }
                }, enabled = !busy) { Text("Update") }
            },
            dismissButton = { TextButton({ found = null }, enabled = !busy) { Text("Later") } },
        )
    }
}
