package com.gexor.runtime.ui.screens

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.gexor.runtime.ReportSync
import com.gexor.runtime.data.credentials.CredentialStore
import kotlinx.coroutines.*

@Composable
fun TestReport() {
    val context = LocalContext.current.applicationContext
    val prefs = remember { ReportSync.prefs(context) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", false)) }
    var status by remember { mutableStateOf(prefs.getString("status", "") ?: "") }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "status") status = prefs.getString(key, "") ?: ""
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    Text("Automatic test reports", style = MaterialTheme.typography.titleLarge)
    Text("GEXOR-CGDS · Private GitHub repository")
    Text("Connect once using a fine-grained GitHub token for GEXOR-CGDS with Contents read and write. App events sync when online. Chat text and keys stay out of reports.")
    TextButton(onClick = {
        val uri = android.net.Uri.parse("https://github.com/settings/personal-access-tokens/new")
            .buildUpon().appendQueryParameter("name", "GEXOR device reports")
            .appendQueryParameter("target_name", "sabbuchouhan1199-hub")
            .appendQueryParameter("contents", "write").build()
        try {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: android.content.ActivityNotFoundException) { status = "Open GitHub fine-grained token settings in a browser." }
    }) { Text("Create token on GitHub") }
    OutlinedTextField(token, { token = it }, label = { Text("GitHub token") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
    Button(enabled = !busy && token.isNotBlank(), onClick = {
        val value = token.trim()
        token = ""
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    CredentialStore(context, diagnostics = true).save(value)
                    check(prefs.edit().putBoolean("enabled", true).putString("status", "Waiting for sync").commit())
                    ReportSync.schedule(context)
                }
                enabled = true
            } catch (_: Exception) { status = "Could not enable sync." }
            finally { busy = false }
        }
    }) { Text(if (enabled) "Update connection" else "Enable automatic sync") }
    if (enabled) TextButton(enabled = !busy, onClick = {
        prefs.edit().putBoolean("enabled", false).putString("status", "Disconnected").apply()
        enabled = false
        CredentialStore(context, diagnostics = true).remove()
    }) { Text("Disconnect") }
    Text(status)
}
