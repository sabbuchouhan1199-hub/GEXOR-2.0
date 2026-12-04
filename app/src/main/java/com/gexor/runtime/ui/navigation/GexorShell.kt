package com.gexor.runtime.ui.navigation

import com.gexor.runtime.Diagnostics
import com.gexor.runtime.updates.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextAlign
import com.gexor.runtime.ui.theme.GexorSpacing
import androidx.compose.ui.semantics.*
import com.gexor.runtime.data.preferences.Appearance
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.screens.*
import kotlinx.coroutines.launch

private enum class Screen(val title: String) {
    CHAT("Welcome"), INTEGRATION("AI integration"), APPEARANCE("Appearance"), REPORT("Diagnostics"), SETTINGS("Settings"), UPDATES("App updates"), ABOUT("About GEXOR")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GexorShell(chat: ChatState, credentials: CredentialSettings, appearance: Appearance, updates: AppUpdates, select: (Appearance) -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.CHAT) }
    var fromSettings by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    UpdateInstaller(updates)
    val drawer = rememberDrawerState(DrawerValue.Closed)
    LaunchedEffect(screen) { Diagnostics.event("screen_" + screen.name) }
    LaunchedEffect(drawer.currentValue) { Diagnostics.event("drawer_" + drawer.currentValue.name) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    fun closeDrawer() { scope.launch { drawer.close() } }
    fun visit(destination: Screen, settingsParent: Boolean = false) {
        fromSettings = settingsParent
        screen = destination
        closeDrawer()
    }
    fun newChat() {
        Diagnostics.event("new_chat")
        if (!chat.hasContent) visit(Screen.CHAT)
        else { closeDrawer(); chat.requestNewChat() }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val halfWidth = maxWidth / 2
    ModalNavigationDrawer(drawerState = drawer, scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f), drawerContent = {
        ModalDrawerSheet(modifier = Modifier.width(halfWidth).fillMaxHeight().semantics { contentDescription = "Navigation drawer" },
            drawerShape = RectangleShape, drawerContainerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(GexorSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
                GexorWordmark(Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally).padding(vertical = GexorSpacing.lg))
                Button(onClick = { newChat() }, modifier = Modifier.fillMaxWidth().heightIn(min = GexorSpacing.touchTarget),
                    contentPadding = PaddingValues(GexorSpacing.sm)) {
                    GexorIcon(GexorGlyph.NEW_CHAT)
                    Spacer(Modifier.width(GexorSpacing.xs))
                    Text("New chat", textAlign = TextAlign.Center)
                }
                Text("WORKSPACE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DrawerEntry("Chat", GexorGlyph.CHAT, screen == Screen.CHAT) { visit(Screen.CHAT) }
                Text("AI SYSTEM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DrawerEntry("AI integration", GexorGlyph.CPU, screen == Screen.INTEGRATION) { visit(Screen.INTEGRATION) }
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(GexorSpacing.sm)) {
                        Text("Offline demo", style = MaterialTheme.typography.labelLarge)
                        Text("Active provider", style = MaterialTheme.typography.labelMedium)
                        Text("Gemini · " + credentials.status.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(GexorSpacing.sm)) {
                HorizontalDivider()
                DrawerEntry("Settings", GexorGlyph.SETTINGS, screen == Screen.SETTINGS || fromSettings) { visit(Screen.SETTINGS) }
                Text("V" + version, Modifier.fillMaxWidth().padding(GexorSpacing.xs), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }) {
        BackHandler(drawer.isOpen || screen != Screen.CHAT) {
            if (drawer.isOpen) closeDrawer() else if (fromSettings) visit(Screen.SETTINGS) else visit(Screen.CHAT)
        }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                CenterAlignedTopAppBar(title = { if (screen == Screen.CHAT) GexorWordmark() else Text(screen.title) }, windowInsets = WindowInsets(0),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        IconButton(onClick = {
                            focus.clearFocus()
                            scope.launch { drawer.open() }
                        }, modifier = Modifier.semantics { contentDescription = "Open navigation menu" }) {
                            GexorIcon(GexorGlyph.MENU)
                        }
                    }, actions = {
                        if (screen == Screen.CHAT) IconButton(onClick = { newChat() },
                            modifier = Modifier.semantics { contentDescription = "New chat" }) { GexorIcon(GexorGlyph.NEW_CHAT) }
                        else IconButton(onClick = { if (fromSettings) visit(Screen.SETTINGS) else visit(Screen.CHAT) },
                            modifier = Modifier.semantics { contentDescription = if (fromSettings) "Back to settings" else "Back to chat" }) { GexorIcon(GexorGlyph.BACK) }
                    })
                if (screen != Screen.UPDATES && updates.available != null) {
                    TextButton(onClick = updates::download, enabled = !updates.checking && !updates.downloading && updates.installFile == null) {
                        Text(if (updates.downloading) "Downloading update…" else "Update available · Update now")
                    }
                }
                if (screen == Screen.CHAT) Welcome(chat, Modifier.fillMaxSize())
                else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(GexorSpacing.lg)) {
                    if (screen == Screen.INTEGRATION) Integration(credentials)
                    else if (screen == Screen.UPDATES) UpdateSettings(updates)
                    else if (screen == Screen.SETTINGS) {
                        SettingsHub(appearance.label, credentials.status.label, version, updates.installed,
                            { visit(Screen.APPEARANCE, true) }, { visit(Screen.INTEGRATION, true) },
                            { visit(Screen.UPDATES, true) }, { visit(Screen.REPORT, true) },
                            { visit(Screen.ABOUT, true) })
                    }
                    else if (screen == Screen.ABOUT) AboutGexor(version, updates.installed)
                    else if (screen == Screen.REPORT) TestReport()
                    else AppearanceSettings(appearance, select)
                }
            }
        }
    }
    }
    if (chat.confirmDiscard) {
        AlertDialog(onDismissRequest = chat::keepDraft, title = { Text("Discard this chat?") },
            text = { Text("Starting a new chat clears temporary messages and the draft.") },
            confirmButton = { TextButton(onClick = { chat.discard(); visit(Screen.CHAT) }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = chat::keepDraft) { Text("Keep chat") } })
    }
}

@Composable
private fun DrawerEntry(label: String, glyph: GexorGlyph, selected: Boolean, action: () -> Unit) {
    Surface(onClick = action, modifier = Modifier.fillMaxWidth().heightIn(min = GexorSpacing.touchTarget)
        .semantics { this.selected = selected }, shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(GexorSpacing.sm), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GexorSpacing.xs)) {
            GexorIcon(glyph)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
