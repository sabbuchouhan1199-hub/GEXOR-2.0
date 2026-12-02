package com.gexor.runtime.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gexor.runtime.data.preferences.Appearance

@Composable
fun Integration() {
    Text("Preliminary configuration", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    Text("Gemini is the planned first provider. Setup will be available in a later version.")
    Spacer(Modifier.height(24.dp))
    HorizontalDivider()
    listOf("Planned provider" to "Gemini", "Connection" to "Not configured",
        "Active model" to "None").forEach { (title, value) ->
        ListItem(headlineContent = { Text(value) }, overlineContent = { Text(title) })
    }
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
