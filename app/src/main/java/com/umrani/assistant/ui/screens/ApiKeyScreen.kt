package com.umrani.assistant.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.PrimaryButton
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.theme.Palette
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

@Composable
fun ApiKeyScreen(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(Prefs.apiKey) }
    var saved by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<String?>(null) }
    var checkOk by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(horizontal = 16.dp)
    ) {
        ScreenTitle("Gemini API Key") { nav.popBackStack() }
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                Text(
                    "Your key stays on this phone, encrypted. It is never sent anywhere except Google Gemini.",
                    color = Palette.TextSecondary, fontSize = 14.sp
                )
                SectionSpacer()
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it; saved = false; checkResult = null },
                    label = { Text("API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SectionSpacer()
                PrimaryButton(
                    if (checking) "Checking..." else "Check API",
                    Modifier.fillMaxWidth()
                ) {
                    if (!checking) {
                        val trimmed = key.trim()
                        if (trimmed.isBlank()) {
                            checkOk = false
                            checkResult = "Enter the API key first, then tap Check API."
                        } else {
                            checking = true
                            checkResult = null
                            scope.launch {
                                val (ok, message) = checkGeminiApiKey(trimmed)
                                checkOk = ok
                                checkResult = message
                                checking = false
                            }
                        }
                    }
                }
                if (checkResult != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        checkResult!!,
                        color = if (checkOk) Palette.Green else Palette.Red,
                        fontSize = 14.sp
                    )
                }
                SectionSpacer()
                PrimaryButton(if (saved) "Saved" else "Save key", Modifier.fillMaxWidth()) {
                    Prefs.apiKey = key
                    saved = true
                }
            }
        }
        SectionSpacer()
        Text(
            "Get a free key from Google AI Studio",
            color = Palette.Teal,
            fontSize = 15.sp,
            modifier = Modifier.clickable {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                )
            }
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Without a key, phone tasks like calls, alarms, torch and Bluetooth still work offline.",
            color = Palette.TextSecondary, fontSize = 13.sp
        )
    }
}

/**
 * Tests a Gemini API key with one lightweight request: listing the models
 * the key can access. Returns whether the key works, plus a message the
 * user can act on. The key itself is only ever sent to Google.
 */
private suspend fun checkGeminiApiKey(apiKey: String): Pair<Boolean, String> =
    withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models")
            .header("x-goog-api-key", apiKey)
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when (response.code) {
                    200 -> {
                        val models = body.split("\"name\"").size - 1
                        if (models > 0) {
                            true to "✓ API key is working — $models models available."
                        } else {
                            true to "✓ API key is working."
                        }
                    }
                    400 -> if (body.contains("API_KEY_INVALID") ||
                        body.contains("API key not valid", ignoreCase = true)
                    ) {
                        false to "✗ Invalid API key. Check the key and try again."
                    } else {
                        false to "✗ Google rejected the request (HTTP 400)."
                    }
                    401, 403 ->
                        false to "✗ Key rejected (HTTP ${response.code}). " +
                            "The key may be restricted or disabled."
                    429 ->
                        true to "✓ Key is valid, but rate-limited right now " +
                            "(HTTP 429). Try again in a minute."
                    else ->
                        false to "✗ Google returned HTTP ${response.code}. Try again."
                }
            }
        } catch (e: IOException) {
            false to "✗ Could not reach Google. Check your internet connection."
        }
    }
