package com.gexor.runtime.ui.navigation

import com.gexor.runtime.Diagnostics
import com.gexor.runtime.channel.*
import androidx.core.content.edit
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
    CHAT("Welcome"), HISTORY("Chat history"), INTEGRATION("AI integration"), APPEARANCE("Appearance"), REPORT("Diagnostics"), SETTINGS("Settings"), UPDATES("App updates"), ABOUT("About GEXOR")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GexorShell(chat: ChatState, credentials: CredentialSettings, appearance: Appearance, updates: ChannelTools, select: (Appearance) -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.CHAT) }
    var fromSettings by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    ChannelInstaller(updates)
    LaunchedEffect(screen) {
        if (!channelDevelopment && (screen == Screen.UPDATES || screen == Screen.REPORT)) {
            screen = Screen.SETTINGS
            fromSettings = false
        }
    }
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
        chat.newChat()
        visit(Screen.CHAT)
    }
    fun switchProvider(selected: Boolean) {
        val epoch = chat.selectLive(selected)
        context.getSharedPreferences("provider", android.content.Context.MODE_PRIVATE).edit {
            putBoolean("gemini", selected)
            putString("epoch", epoch)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val drawerWidth = maxWidth * 0.75f
    ModalNavigationDrawer(drawerState = drawer, scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f), drawerContent = {
        ModalDrawerSheet(modifier = Modifier.width(drawerWidth).fillMaxHeight().semantics { contentDescription = "Navigation drawer" },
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
                DrawerEntry("Chat history", GexorGlyph.CHAT, screen == Screen.HISTORY) { visit(Screen.HISTORY) }
                Text("AI SYSTEM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DrawerEntry("AI integration", GexorGlyph.CPU, screen == Screen.INTEGRATION) { visit(Screen.INTEGRATION) }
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
                CenterAlignedTopAppBar(title = { if (screen == Screen.CHAT) ProviderMenu(chat.live) { selected ->
                        if (selected && credentials.status != KeyStatus.SAVED) visit(Screen.INTEGRATION)
                        else switchProvider(selected)
                    } else Text(screen.title) }, windowInsets = WindowInsets(0),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        IconButton(onClick = {
                            focus.clearFocus()
                            scope.launch { drawer.open() }
                        }, modifier = Modifier.semantics { contentDescription = "Open navigation menu" }) {
                            GexorIcon(GexorGlyph.MENU)
                        }
                    }, actions = {
                        if (screen == Screen.CHAT || screen == Screen.HISTORY) IconButton(onClick = { newChat() },
                            modifier = Modifier.semantics { contentDescription = "New chat" }) { GexorIcon(GexorGlyph.NEW_CHAT) }
                        else IconButton(onClick = { if (fromSettings) visit(Screen.SETTINGS) else visit(Screen.CHAT) },
                            modifier = Modifier.semantics { contentDescription = if (fromSettings) "Back to settings" else "Back to chat" }) { GexorIcon(GexorGlyph.BACK) }
                    })
                if (screen != Screen.UPDATES) ChannelUpdateBanner(updates)
                if (chat.storageError) Text("Chat history could not be saved or opened. Check device storage and reopen GEXOR.", Modifier.padding(GexorSpacing.md), color = MaterialTheme.colorScheme.error)
                if (chat.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (screen == Screen.HISTORY) HistoryScreen(chat, { visit(Screen.CHAT) }) { id -> chat.openChat(id); visit(Screen.CHAT) }
                else if (screen == Screen.CHAT) Welcome(chat, Modifier.fillMaxSize(), credentials.status == KeyStatus.SAVED && !credentials.busy) { visit(Screen.INTEGRATION) }
                else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(GexorSpacing.lg)) {
                    if (screen == Screen.INTEGRATION) Integration(credentials, chat, ::switchProvider)
                    else if (screen == Screen.UPDATES) ChannelUpdateSettings(updates)
                    else if (screen == Screen.SETTINGS) {
                        SettingsHub(appearance.label, version,
                            { visit(Screen.APPEARANCE, true) }, { visit(Screen.INTEGRATION, true) },
                            { visit(Screen.UPDATES, true) }, { visit(Screen.REPORT, true) },
                            { visit(Screen.ABOUT, true) })
                    }
                    else if (screen == Screen.ABOUT) AboutGexor(version)
                    else if (screen == Screen.REPORT) ChannelReportSettings()
                    else AppearanceSettings(appearance, select)
                }
            }
        }
    }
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
