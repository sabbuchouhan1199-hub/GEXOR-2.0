package com.gexor.runtime.ui.screens

import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.channel.channelDevelopment
import com.gexor.runtime.ui.theme.GexorSpacing

@Composable
fun SettingsHub(
    appearance: String, version: String,
    openAppearance: () -> Unit, openIntegration: () -> Unit, openUpdates: () -> Unit,
    openDiagnostics: () -> Unit, openAbout: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
        SettingsGroup("Personalization") {
            SettingsRow("Appearance", appearance, GexorGlyph.APPEARANCE, openAppearance)
        }
        SettingsGroup("AI system") {
            SettingsRow("AI integration", "Manage providers and API keys", GexorGlyph.CPU, openIntegration)
        }
        if (channelDevelopment) SettingsGroup("System") {
            SettingsRow("App updates", "Check for new versions", GexorGlyph.RETRY, openUpdates)
            HorizontalDivider(Modifier.padding(horizontal = GexorSpacing.md))
            SettingsRow("Diagnostics", "Manage private development reports", GexorGlyph.DIAGNOSTICS, openDiagnostics)
        }
        SettingsGroup("Information") {
            SettingsRow("About GEXOR", "Version " + version, GexorGlyph.INFO, openAbout)
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsRow(title: String, detail: String, icon: GexorGlyph, action: () -> Unit) {
    Surface(onClick = action, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min = GexorSpacing.touchTarget).padding(GexorSpacing.md),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
            GexorIcon(icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GexorSpacing.xs)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GexorIcon(GexorGlyph.NEXT)
        }
    }
}

@Composable
fun AboutGexor(version: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GexorSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Brand()
        Text(GEXOR_TAGLINE, style = MaterialTheme.typography.bodyLarge)
        Text("Version " + version, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("GEXOR is an AI workspace designed for simple, flexible conversations and secure provider configuration. Choose live Gemini replies or a local offline demo.",
            style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(GexorSpacing.lg), verticalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
                Text("Developed by", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("HASAN TECH STUDIO", style = MaterialTheme.typography.titleLarge)
                HorizontalDivider()
                Text("Contact us", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelectionContact()
                TextButton(onClick = {
                    try {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO,
                            "mailto:sabbuchouhan1199@gmail.com".toUri()))
                    } catch (_: android.content.ActivityNotFoundException) {
                        android.widget.Toast.makeText(context, "No email app available", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Send email") }
            }
        }
    }
}

@Composable
private fun SelectionContact() {
    androidx.compose.foundation.text.selection.SelectionContainer {
        Text("sabbuchouhan1199@gmail.com", style = MaterialTheme.typography.bodyLarge)
    }
}
