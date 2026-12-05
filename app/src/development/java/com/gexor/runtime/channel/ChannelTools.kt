package com.gexor.runtime.channel

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.gexor.runtime.updates.AppUpdates
import com.gexor.runtime.updates.UpdateInstaller
import com.gexor.runtime.updates.UpdateSettings
import com.gexor.runtime.ui.screens.TestReport

const val channelDevelopment = true
typealias ChannelTools = AppUpdates

@Composable
fun ChannelInstaller(tools: ChannelTools) = UpdateInstaller(tools)

@Composable
fun ChannelUpdateBanner(tools: ChannelTools) {
    if (tools.available != null) {
        TextButton(onClick = tools::download, enabled = !tools.checking && !tools.downloading && tools.installFile == null) {
            Text(if (tools.downloading) "Downloading update…" else if (tools.available?.development == true) "Development update · Update now" else "Update available · Update now")
        }
    }
}

@Composable
fun ChannelUpdateSettings(tools: ChannelTools) {
    Text("Update channel: " + if (tools.developmentUpdates) "Development" else "Stable")
    Text(if (tools.developmentUpdates)
        "Rapid test builds may contain bugs. Full verification is pending."
        else "Only releases that passed full automated verification.")
    TextButton(
        enabled = !tools.checking && !tools.downloading && tools.installFile == null,
        onClick = { tools.setDevelopmentUpdates(!tools.developmentUpdates) }
    ) {
        Text(if (tools.developmentUpdates) "Switch to stable updates" else "Enable development updates")
    }
    UpdateSettings(tools)
}

@Composable
fun ChannelReportSettings() = TestReport()
