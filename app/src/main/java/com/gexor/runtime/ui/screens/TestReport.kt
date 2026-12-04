package com.gexor.runtime.ui.screens

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.gexor.runtime.ReportSync
import kotlinx.coroutines.*

@Composable
fun TestReport() {
    val context = LocalContext.current.applicationContext
    val prefs = remember { ReportSync.prefs(context) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", false)) }
    var saved by remember { mutableStateOf<Boolean?>(null) }
    var reconnect by remember { mutableStateOf(prefs.getBoolean("reconnect", false)) }
    var storageError by remember { mutableStateOf(false) }
    LaunchedEffect(enabled, busy) {
        if (!busy) {
            try { saved = withContext(Dispatchers.IO) { ReportSync.hasSavedCredential(context) }; storageError = false }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { saved = null; storageError = true }
        }
    }
    var status by remember { mutableStateOf(prefs.getString("status", "") ?: "") }
    var lastSync by remember { mutableStateOf(prefs.getString("lastSuccessfulSync", null) ?: prefs.getString("status", "")?.takeIf { it.startsWith("Last synced ") }?.removePrefix("Last synced ")) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "enabled") enabled = prefs.getBoolean("enabled", false)
            if (key == "status") status = prefs.getString(key, "") ?: ""
            if (key == "lastSuccessfulSync") lastSync = prefs.getString(key, null)
            if (key == "reconnect") reconnect = prefs.getBoolean("reconnect", false)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    Text("Automatic test reports", style = MaterialTheme.typography.titleLarge)
    Text("GEXOR-CGDS · Private GitHub repository")
    Text(when {
        storageError -> "Saved token storage unavailable"
        enabled && saved == true -> "GitHub token saved on device · Sync enabled"
        saved == true -> "GitHub token saved on device · Sync disabled"
        saved == false -> "No saved GitHub token"
        else -> "Checking saved token…"
    })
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
                    ReportSync.connect(context, value)
                }
                enabled = true
            } catch (_: Exception) { status = "Could not enable sync." }
            finally { busy = false }
        }
    }) { Text(if (enabled && saved == true) "Replace token" else if (reconnect) "Reconnect" else "Enable automatic sync") }
    if (enabled && saved == true) TextButton(enabled = !busy, onClick = {
        busy = true
        scope.launch {
            try { withContext(Dispatchers.IO) { ReportSync.upload(context) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Could not retry saved connection." }
            finally { busy = false }
        }
    }) { Text("Retry saved connection") }
    if (enabled) TextButton(enabled = !busy, onClick = {
        busy = true
        scope.launch {
            try { withContext(Dispatchers.IO) { ReportSync.disconnect(context) } }
            catch (_: Exception) { status = "Could not finish disconnecting. Check local storage and retry." }
            finally { busy = false }
        }
    }) { Text("Disconnect") }
    if (!enabled) TextButton(enabled = !busy, onClick = { confirmClear = true }) { Text("Clear pending local reports") }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text("Clear pending reports?") },
        text = { Text("Deletes queued reports from this phone only. Already uploaded GitHub reports remain. New local events may still be recorded.") },
        confirmButton = { TextButton(onClick = {
            confirmClear = false
            busy = true
            scope.launch {
                try { withContext(Dispatchers.IO) { ReportSync.clearLocalReports(context) }; status = "Pending local reports cleared." }
                catch (_: Exception) { status = "Could not clear pending reports." }
                finally { busy = false }
            }
        }) { Text("Clear") } }, dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } })
    Text("Local queue limit: 4 MiB. New events are omitted when full.")
    Text("Last successful report sync: " + (lastSync ?: "Not recorded"))
    Text(status)
}
