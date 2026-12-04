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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.gexor.runtime.data.preferences.Appearance
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.screens.*
import kotlinx.coroutines.launch

private enum class Screen(val title: String) {
    CHAT("Welcome"), INTEGRATION("AI integration"), APPEARANCE("Appearance"), REPORT("Test report"), SETTINGS("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GexorShell(chat: ChatState, credentials: CredentialSettings, appearance: Appearance, updates: AppUpdates, select: (Appearance) -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.CHAT) }
    UpdateInstaller(updates)
    val drawer = rememberDrawerState(DrawerValue.Closed)
    LaunchedEffect(screen) { Diagnostics.event("screen_" + screen.name) }
    LaunchedEffect(drawer.currentValue) { Diagnostics.event("drawer_" + drawer.currentValue.name) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    fun closeDrawer() { scope.launch { drawer.close() } }
    fun visit(destination: Screen) {
        screen = destination
        closeDrawer()
    }
    fun newChat() {
        Diagnostics.event("new_chat")
        if (!chat.hasContent) visit(Screen.CHAT)
        else { closeDrawer(); chat.requestNewChat() }
    }
    ModalNavigationDrawer(drawerState = drawer, drawerContent = {
        ModalDrawerSheet {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                Brand(compact = true)
                Spacer(Modifier.height(24.dp))
                NavigationDrawerItem(label = { Text("New chat") }, selected = false, onClick = { newChat() })
                NavigationDrawerItem(label = { Text("AI integration") },
                    selected = screen == Screen.INTEGRATION, onClick = { visit(Screen.INTEGRATION) })
                Text("Gemini · ${credentials.status.label}\nActive provider · Offline demo",
                    Modifier.padding(start = 16.dp, end = 12.dp, bottom = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
                NavigationDrawerItem(label = { Text("Test report") },
                    selected = screen == Screen.REPORT, onClick = { visit(Screen.REPORT) })
                HorizontalDivider()
                NavigationDrawerItem(label = { Text("Appearance") },
                    selected = screen == Screen.APPEARANCE, onClick = { visit(Screen.APPEARANCE) })
            }
            NavigationDrawerItem(label = { Text("Settings") }, modifier = Modifier.padding(16.dp),
                selected = screen == Screen.SETTINGS, onClick = { visit(Screen.SETTINGS) })
        }
    }) {
        BackHandler(drawer.isOpen || screen != Screen.CHAT) {
            if (drawer.isOpen) closeDrawer() else screen = Screen.CHAT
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
                    })
                if (screen != Screen.SETTINGS && updates.available != null) {
                    TextButton(onClick = updates::download, enabled = !updates.checking && !updates.downloading && updates.installFile == null) {
                        Text(if (updates.downloading) "Downloading update…" else "Update available · Update now")
                    }
                }
                if (screen == Screen.CHAT) Welcome(chat, Modifier.fillMaxSize())
                else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    if (screen == Screen.INTEGRATION) Integration(credentials)
                    else if (screen == Screen.SETTINGS) UpdateSettings(updates)
                    else if (screen == Screen.REPORT) TestReport()
                    else AppearanceSettings(appearance, select)
                }
            }
        }
    }
    if (chat.confirmDiscard) {
        AlertDialog(onDismissRequest = chat::keepDraft, title = { Text("Discard this chat?") },
            text = { Text("Starting a new chat clears temporary messages and the draft.") },
            confirmButton = { TextButton(onClick = { chat.discard(); screen = Screen.CHAT }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = chat::keepDraft) { Text("Keep chat") } })
    }
}
