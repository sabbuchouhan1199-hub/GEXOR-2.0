package com.gexor.runtime.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.theme.GexorSpacing

@Composable
fun SettingsHub(
    appearance: String, credential: String, version: String, build: Long,
    openAppearance: () -> Unit, openIntegration: () -> Unit, openUpdates: () -> Unit,
    openDiagnostics: () -> Unit, openAbout: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
        SettingsGroup("Personalization") {
            SettingsRow("Appearance", appearance, GexorGlyph.APPEARANCE, openAppearance)
        }
        SettingsGroup("AI system") {
            SettingsRow("AI integration", "Offline demo · Gemini " + credential, GexorGlyph.CPU, openIntegration)
        }
        SettingsGroup("System") {
            SettingsRow("App updates", "Installed build " + build, GexorGlyph.RETRY, openUpdates)
            HorizontalDivider(Modifier.padding(horizontal = GexorSpacing.md))
            SettingsRow("Diagnostics", "Private reports and sync", GexorGlyph.DIAGNOSTICS, openDiagnostics)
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
fun AboutGexor(version: String, build: Long) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GexorSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Brand()
        Text(GEXOR_TAGLINE, style = MaterialTheme.typography.bodyLarge)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(GexorSpacing.lg), verticalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
                Text("Version " + version, style = MaterialTheme.typography.titleLarge)
                Text("Build " + build)
                HorizontalDivider()
                Text("Platform · Android")
                Text("Technology · Kotlin and Jetpack Compose")
                Text("Distribution · Personal APK")
                Text("Active provider · Offline demo", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
