package com.gexor.runtime.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gexor.runtime.data.history.*
import com.gexor.runtime.provider.Phase
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.theme.GexorSpacing

@Composable
fun ProviderMenu(live: Boolean, select: (Boolean) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, modifier = Modifier.semantics { contentDescription = "Change provider" }) {
            Text(if (live) "Gemini ▾" else "Offline demo ▾", style = MaterialTheme.typography.titleMedium)
        }
        DropdownMenu(expanded, { expanded = false }) {
            listOf(false to "Offline demo", true to "Gemini").forEach { (value,label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; select(value) })
            }
        }
    }
}

@Composable
fun HistoryScreen(chat: ChatState, welcome: () -> Unit, open: (String) -> Unit) {
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var edited by rememberSaveable { mutableStateOf("") }
    if (chat.headers.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No saved chats yet") }
    else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = GexorSpacing.md)) {
        items(chat.headers, key = { it.id }) { header ->
            var menu by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(onClick = { open(header.id) }, modifier = Modifier.weight(1f)) {
                    Text(header.title, Modifier.padding(GexorSpacing.md), style = MaterialTheme.typography.titleMedium)
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Chat options" }) { GexorIcon(GexorGlyph.MORE) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; edited = header.title; renameId = header.id })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; deleteId = header.id })
                    }
                }
            }
            HorizontalDivider()
        }
    }
    renameId?.let { id ->
        AlertDialog(onDismissRequest = { renameId = null }, title = { Text("Rename chat") },
            text = { OutlinedTextField(edited, { edited = it.take(80) }, singleLine = true, label = { Text("Chat title") }) },
            confirmButton = { TextButton(enabled = edited.isNotBlank(), onClick = { chat.rename(id,edited); renameId = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renameId = null }) { Text("Cancel") } })
    }
    deleteId?.let { id ->
        AlertDialog(onDismissRequest = { deleteId = null }, title = { Text("Delete this chat?") },
            text = { Text(chat.headers.find { it.id == id }?.title.orEmpty()) },
            confirmButton = { TextButton(onClick = { val current = chat.isOpen(id); chat.deleteChat(id); deleteId = null; if (current) welcome() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Cancel") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyDetails(turn: ChatTurn, headers: List<ChatHeader>, close: () -> Unit, open: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(GexorSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
            Text("Reply details", style = MaterialTheme.typography.headlineSmall)
            Text("Usage details", style = MaterialTheme.typography.titleMedium)
            when {
                turn.local -> { Detail("Provider","Local history"); Detail("Gemini API calls","0") }
                turn.model == "offline-demo" -> { Detail("Provider","Offline demo"); Detail("Gemini API calls","0") }
                else -> {
                    Detail("Provider","Gemini")
                    Detail("Model",turn.model)
                    val usage = turn.reply.usage
                    if (usage == null) Text(if (turn.reply.phase in setOf(Phase.SENDING,Phase.STREAMING)) "Usage pending" else "Final usage unavailable")
                    else {
                        Detail("Input tokens", usage.input?.toString() ?: "Unavailable")
                        Detail("Output tokens", usage.output?.toString() ?: "Unavailable")
                        usage.thinking?.let { Detail("Thinking tokens",it.toString()) }
                        Detail("Total tokens", usage.total?.toString() ?: "Unavailable")
                    }
                }
            }
            if (turn.sources.isNotEmpty()) {
                HorizontalDivider()
                Text("Used chats", style = MaterialTheme.typography.titleMedium)
                turn.sources.forEach { id ->
                    val header = headers.find { it.id == id }
                    if (header == null) Text("Deleted chat")
                    else TextButton(onClick = { open(id) }) { Text(header.title); GexorIcon(GexorGlyph.NEXT) }
                }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(1f))
        Text(value)
    }
}
