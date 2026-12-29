package com.nxtspot.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private val Context.authStore by preferencesDataStore("auth")
private val REFRESH = stringPreferencesKey("refresh_token")

private class ApiError(val code: Int, message: String) : Exception(message)
private data class Session(val token: String, val userId: String, val email: String)

private suspend fun post(
    path: String, body: JSONObject, token: String? = null, prefer: String? = null,
): JSONObject = withContext(Dispatchers.IO) {
    val c = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
    try {
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.doOutput = true
        c.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
        c.setRequestProperty("Content-Type", "application/json")
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        if (prefer != null) c.setRequestProperty("Prefer", prefer)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val stream = if (code < 300) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val json = if (text.startsWith("{")) JSONObject(text) else JSONObject()
        if (code >= 300) {
            val msg = json.optString("msg")
                .ifEmpty { json.optString("error_description") }
                .ifEmpty { json.optString("message") }
                .ifEmpty { "Request failed ($code)" }
            throw ApiError(code, msg)
        }
        json
    } finally {
        c.disconnect()
    }
}

private suspend fun keep(context: Context, json: JSONObject): Session {
    context.authStore.edit { it[REFRESH] = json.getString("refresh_token") }
    val user = json.getJSONObject("user")
    return Session(json.getString("access_token"), user.getString("id"), user.optString("email"))
}

private suspend fun saveCity(s: Session, city: String) {
    post(
        "/rest/v1/profiles",
        JSONObject().put("id", s.userId).put("home_city", city),
        s.token,
        "resolution=merge-duplicates,return=minimal",
    )
}

@Composable
fun ProfileScreen(city: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<Session?>(null) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            message = ""
            try {
                block()
            } catch (e: ApiError) {
                message = e.message.orEmpty()
            } catch (e: IOException) {
                message = "Can't connect. Check your internet and try again."
            }
            busy = false
        }
    }

    // Restore the saved session
    LaunchedEffect(Unit) {
        run {
            val saved = context.authStore.data.first()[REFRESH] ?: return@run
            try {
                session = withContext(NonCancellable) {
                    keep(context, post("/auth/v1/token?grant_type=refresh_token",
                        JSONObject().put("refresh_token", saved)))
                }
            } catch (e: ApiError) {
                if (e.code == 400 || e.code == 401) context.authStore.edit { it.clear() }
                throw e
            }
        }
    }

    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val s = session
        if (BuildConfig.SUPABASE_URL.isEmpty() || BuildConfig.SUPABASE_KEY.isEmpty()) {
            Text("Sign-in is not configured in this build.")
        } else if (s != null) {
            Text("Signed in as ${s.email}")
            OutlinedButton({
                run {
                    try {
                        post("/auth/v1/logout?scope=local", JSONObject(), s.token)
                    } finally {
                        context.authStore.edit { it.clear() }
                        session = null
                    }
                }
            }, enabled = !busy) { Text("Sign out") }
        } else {
            OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(),
                label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(),
                label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            val ready = !busy && email.contains('@') && password.length >= 6
            fun body() = JSONObject().put("email", email.trim()).put("password", password)
            Button({
                run {
                    val signedIn = keep(context, post("/auth/v1/token?grant_type=password", body()))
                    session = signedIn
                    password = ""
                    saveCity(signedIn, city)
                }
            }, Modifier.fillMaxWidth(), enabled = ready) { Text("Sign in") }
            TextButton({
                run {
                    val result = post("/auth/v1/signup", body())
                    if (result.has("access_token")) {
                        session = keep(context, result)
                        saveCity(session!!, city)
                    } else {
                        message = "Check your email to confirm, then sign in."
                    }
                }
            }, enabled = ready) { Text("Create account") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
    }
}
