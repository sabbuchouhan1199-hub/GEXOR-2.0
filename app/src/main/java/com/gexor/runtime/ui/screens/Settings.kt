package com.gexor.runtime.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gexor.runtime.data.preferences.Appearance

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Integration(settings: CredentialSettings, chat: ChatState, select: (Boolean) -> Unit) {
    val entry = remember { TextFieldState() }
    var confirmRemoval by remember { mutableStateOf(false) }
    Text("AI providers", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))
    Text("Configure providers for your workspace.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(16.dp))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Google Gemini", style = MaterialTheme.typography.titleLarge)
            Text(if (chat.verified && settings.status == KeyStatus.SAVED) "Connected · Reply received" else settings.status.label, style = MaterialTheme.typography.bodyLarge)
            Text("Gemini 3.1 Flash-Lite uses your key. Sending shares your message and recent Gemini chat context, including replies you stop, with Google. Asking about saved history can share relevant excerpts from eligible local conversations. You can disable automatic recall or exclude chats. Temporary chats are not saved, but live requests still go to Google.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(16.dp))
    Text("API key", style = MaterialTheme.typography.labelLarge)
    BasicSecureTextField(state = entry,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .semantics { contentDescription = "Gemini API key" }
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .padding(12.dp),
        textObfuscationMode = TextObfuscationMode.Hidden,
        inputTransformation = InputTransformation.maxLengthTrim(4096),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        enabled = !settings.busy)
    Spacer(Modifier.height(12.dp))
    Button(modifier = Modifier.fillMaxWidth(), enabled = !settings.busy && entry.text.isNotBlank(), onClick = {
        chat.credentialChanged()
        settings.save(entry.text.toString())
        entry.edit { replace(0, length, "") }
    }) { Text(if (settings.status == KeyStatus.SAVED) "Replace key" else "Save key") }
    if (settings.status == KeyStatus.SAVED || settings.status == KeyStatus.UNKNOWN) {
        TextButton(enabled = !settings.busy, onClick = { confirmRemoval = true }) { Text("Remove key") }
    }
    if (settings.error) Text("Couldn’t verify local storage. Remove the stored key or enter a replacement.", color = MaterialTheme.colorScheme.error)
    Spacer(Modifier.height(12.dp))
    Text("Your key is encrypted on this device. A saved key does not mean the provider is connected.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !chat.live, onClick = { select(false) }, label = { Text("Offline demo") })
        FilterChip(selected = chat.live, onClick = { select(true) },
            enabled = settings.status == KeyStatus.SAVED && !settings.busy, label = { Text("Gemini") })
    }
    if (confirmRemoval) AlertDialog(onDismissRequest = { confirmRemoval = false },
        title = { Text("Remove the saved key?") },
        confirmButton = { TextButton(onClick = {
            confirmRemoval = false
            entry.edit { replace(0, length, "") }
            chat.credentialChanged()
            settings.remove()
            select(false)
        }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text("Cancel") } })
}

@Composable
fun AppearanceSettings(current: Appearance, select: (Appearance) -> Unit) {
    Text("Choose a theme", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(12.dp))
    Column(Modifier.selectableGroup()) {
        Appearance.entries.forEach { mode ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .selectable(mode == current, role = Role.RadioButton) { select(mode) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = current == mode, onClick = null)
                Spacer(Modifier.width(16.dp))
                Text(mode.label)
            }
        }
    }
}
