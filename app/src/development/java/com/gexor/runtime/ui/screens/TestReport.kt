package com.gexor.runtime.ui.screens

import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.gexor.runtime.ReportSync
import kotlinx.coroutines.*

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun TestReport() {
    val context = LocalContext.current.applicationContext
    val prefs = remember { ReportSync.prefs(context) }
    val scope = rememberCoroutineScope()
    val token = remember { TextFieldState() }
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
    Text("Diagnostic sync", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(12.dp))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Connection", style = MaterialTheme.typography.titleLarge)
            Text(when {
        storageError -> "Saved token storage unavailable"
        enabled && saved == true -> "GitHub token saved on device · Sync enabled"
        saved == true -> "GitHub token saved on device · Sync disabled"
        saved == false -> "No saved GitHub token"
        else -> "Checking saved token…"
    })
            if (enabled && saved == true) OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try { withContext(Dispatchers.IO) { ReportSync.upload(context) } }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { status = "Could not retry saved connection." }
                    finally { busy = false }
                }
            }) { Text("Retry saved connection") }
            if (enabled) TextButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try { withContext(Dispatchers.IO) { ReportSync.disconnect(context) } }
                    catch (_: Exception) { status = "Could not finish disconnecting. Check local storage and retry." }
                    finally { busy = false }
                }
            }) { Text("Disconnect") }
            HorizontalDivider()
            Text("Last successful report sync", style = MaterialTheme.typography.labelLarge)
            Text(lastSync?.let { value -> runCatching { java.time.Instant.parse(value).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss")) }.getOrDefault(value) } ?: "Not recorded")
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("GEXOR-CGDS · Private reports", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(16.dp))
    Text("Connection management", style = MaterialTheme.typography.titleLarge)
    Text("Connect using a fine-grained token limited to GEXOR-CGDS, with Contents read/write. Chat text and credentials are excluded from reports.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = {
        val uri = "https://github.com/settings/personal-access-tokens/new".toUri()
            .buildUpon().appendQueryParameter("name", "GEXOR device reports")
            .appendQueryParameter("target_name", "sabbuchouhan1199-hub")
            .appendQueryParameter("contents", "write").build()
        try {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: android.content.ActivityNotFoundException) { status = "Open GitHub fine-grained token settings in a browser." }
    }) { Text("Create token on GitHub") }
    Text("GitHub token", style = MaterialTheme.typography.labelLarge)
    BasicSecureTextField(state = token,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .semantics { contentDescription = "GitHub token" }
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .padding(12.dp),
        textObfuscationMode = TextObfuscationMode.Hidden,
        inputTransformation = InputTransformation.maxLengthTrim(4096),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        enabled = !busy)
    Button(enabled = !busy && token.text.isNotBlank(), onClick = {
        val value = token.text.toString().trim()
        token.edit { replace(0, length, "") }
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
    Spacer(Modifier.height(16.dp))
    Text("Local reports", style = MaterialTheme.typography.titleLarge)
    Text("Queue limit: 4 MiB. New events are omitted when full.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
