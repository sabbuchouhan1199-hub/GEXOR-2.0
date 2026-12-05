package com.gexor.runtime.updates

import androidx.core.net.toUri
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import com.gexor.runtime.ui.theme.GexorSpacing
import androidx.core.content.FileProvider

@Composable
fun UpdateInstaller(updates: AppUpdates) {
    val context = LocalContext.current
    var awaitingPermission by rememberSaveable { mutableStateOf(false) }
    fun install() {
        val file = updates.installFile ?: return
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = ClipData.newRawUri("GEXOR update", uri)
            context.startActivity(intent)
            updates.installerResult("Confirm the update in Android.")
        } catch (_: Exception) { updates.installerResult("Could not open the Android installer. Try again.") }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        awaitingPermission = false
        if (context.packageManager.canRequestPackageInstalls()) install()
        else updates.installerResult("Allow installs from GEXOR to install this update.")
    }
    LaunchedEffect(updates.installFile) {
        if (updates.installFile == null || awaitingPermission) return@LaunchedEffect
        if (context.packageManager.canRequestPackageInstalls()) install()
        else try {
            awaitingPermission = true
            permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, ("package:" + context.packageName).toUri()))
        } catch (_: Exception) {
            awaitingPermission = false
            updates.installerResult("Open Android settings and allow installs from GEXOR.")
        }
    }
}

@Composable
fun UpdateSettings(updates: AppUpdates) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(GexorSpacing.xl), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
            com.gexor.runtime.ui.components.GexorIcon(com.gexor.runtime.ui.components.GexorGlyph.RETRY)
            Text(updates.status, style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (updates.checking || updates.downloading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Installed version " + version, style = MaterialTheme.typography.bodyLarge)
            Text("Build " + updates.installed, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(GexorSpacing.lg))
    val enabled = !updates.checking && !updates.downloading && updates.installFile == null
    OutlinedButton(onClick = updates::check, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
    if (updates.available != null) Button(onClick = updates::download, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Update now") }
    Spacer(Modifier.height(GexorSpacing.md))
    Text("Automatic checks are enabled. Android confirmation is required to install a verified signed update.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
