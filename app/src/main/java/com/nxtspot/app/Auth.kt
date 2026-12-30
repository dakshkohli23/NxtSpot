package com.nxtspot.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

val Context.authStore by preferencesDataStore("auth")
val REFRESH = stringPreferencesKey("refresh_token")
val ACCESS = stringPreferencesKey("access_token")
val EMAIL = stringPreferencesKey("email")
val USER = stringPreferencesKey("user_id")
val NAME = stringPreferencesKey("username")

class ApiError(val code: Int, message: String) : Exception(message)

private suspend fun post(
    path: String, body: JSONObject, token: String? = null, prefer: String? = null, method: String = "POST",
): JSONObject = withContext(Dispatchers.IO) {
    val c = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
    try {
        c.requestMethod = method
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
            throw ApiError(code, json.optString("msg")
                .ifEmpty { json.optString("error_description") }
                .ifEmpty { json.optString("message") }
                .ifEmpty { "Request failed ($code)" })
        }
        json
    } finally {
        c.disconnect()
    }
}

private suspend fun keep(context: Context, json: JSONObject) {
    val user = json.getJSONObject("user")
    context.authStore.edit {
        it[REFRESH] = json.getString("refresh_token")
        it[ACCESS] = json.getString("access_token")
        it[USER] = user.getString("id")
        it[EMAIL] = user.optString("email")
    }
}

// Offline users stay signed in; only a rejected token signs them out
suspend fun refreshSession(context: Context) {
    val saved = context.authStore.data.first()[REFRESH] ?: return
    try {
        withContext(NonCancellable) {
            keep(context, post("/auth/v1/token?grant_type=refresh_token",
                JSONObject().put("refresh_token", saved)))
        }
    } catch (e: ApiError) {
        if (e.code == 400 || e.code == 401) context.authStore.edit { it.clear() }
    } catch (_: IOException) {
    }
}

suspend fun saveCity(token: String, userId: String, city: String) {
    post("/rest/v1/profiles", JSONObject().put("id", userId).put("home_city", city),
        token, "resolution=merge-duplicates,return=minimal")
}

suspend fun signOut(context: Context) {
    val token = context.authStore.data.first()[ACCESS]
    try {
        post("/auth/v1/logout?scope=local", JSONObject(), token)
    } catch (_: ApiError) {
    } catch (_: IOException) {
    }
    context.authStore.edit { it.clear() }
}

@Composable
fun AuthScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var signUp by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        message = when {
            BuildConfig.SUPABASE_URL.isEmpty() || BuildConfig.SUPABASE_KEY.isEmpty() ->
                "Sign-in is not configured in this build."
            !email.contains('@') -> "Enter your email address."
            password.length < 6 -> "Use a password of at least 6 characters."
            signUp && password != repeat -> "The passwords don't match."
            else -> ""
        }
        if (message.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                val body = JSONObject().put("email", email.trim()).put("password", password)
                val result = post(
                    if (signUp) "/auth/v1/signup" else "/auth/v1/token?grant_type=password", body)
                if (result.has("access_token")) keep(context, result)
                else {
                    signUp = false
                    message = "Check your email to confirm, then sign in."
                }
            } catch (e: ApiError) {
                message = e.message.orEmpty()
            } catch (_: IOException) {
                message = "Can't connect. Check your internet and try again."
            }
            busy = false
        }
    }

    @Composable
    fun field(value: String, label: String, secret: Boolean, onChange: (String) -> Unit) =
        OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) },
            singleLine = true,
            visualTransformation = if (secret) PasswordVisualTransformation()
                else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (secret) KeyboardType.Password else KeyboardType.Email))

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        Text(if (signUp) "Create your account" else "Welcome back",
            style = MaterialTheme.typography.displaySmall)
        field(email, "Email", false) { email = it }
        field(password, "Password", true) { password = it }
        if (signUp) field(repeat, "Repeat password", true) { repeat = it }
        Button({ submit() }, Modifier.fillMaxWidth().height(54.dp), enabled = !busy) {
            Text(if (signUp) "Create account" else "Sign in")
        }
        if (!signUp) TextButton({
            if (!email.contains('@')) message = "Enter your email first."
            else {
                busy = true
                scope.launch {
                    message = try {
                        post("/auth/v1/recover?redirect_to=nxtspot%3A%2F%2Freset", JSONObject().put("email", email.trim()))
                        "If that email has an account, a reset link is on its way. Open it on this phone."
                    } catch (e: ApiError) {
                        e.message.orEmpty()
                    } catch (_: IOException) {
                        "Can't connect. Check your internet and try again."
                    }
                    busy = false
                }
            }
        }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Forgot password?") }
        TextButton({ signUp = !signUp; message = "" }, Modifier.fillMaxWidth(), enabled = !busy) {
            Text(if (signUp) "I already have an account" else "New here? Create an account")
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
    }
}

// Shown when the app is opened from a password reset email
@Composable
fun NewPassword(token: String, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Set a new password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!done) OutlinedTextField(password, { password = it }, label = { Text("New password") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation())
                if (message.isNotEmpty()) Text(message)
            }
        },
        confirmButton = {
            TextButton({
                if (done) onClose()
                else {
                    busy = true
                    scope.launch {
                        try {
                            post("/auth/v1/user", JSONObject().put("password", password), token, method = "PUT")
                            done = true
                            message = "Password changed."
                        } catch (e: ApiError) {
                            message = e.message.orEmpty()
                        } catch (_: IOException) {
                            message = "Can't connect. Try again."
                        }
                        busy = false
                    }
                }
            }, enabled = !busy && (done || password.length >= 6)) { Text(if (done) "Done" else "Save") }
        },
        dismissButton = { if (!done) TextButton(onClose, enabled = !busy) { Text("Cancel") } },
    )
}
