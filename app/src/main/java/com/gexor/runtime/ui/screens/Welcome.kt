package com.gexor.runtime.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import com.gexor.runtime.provider.Phase
import com.gexor.runtime.data.history.ChatTurn
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.theme.GexorSpacing
import kotlinx.coroutines.launch

@Composable
fun Welcome(chat: ChatState, modifier: Modifier = Modifier, liveReady: Boolean = true, openIntegration: () -> Unit = {}) {
    val stream by chat.stream.collectAsState()
    val busy = stream.phase == Phase.SENDING || stream.phase == Phase.STREAMING
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val atLatest by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 } }
    val lastUser = chat.latest?.id
    var detailsId by remember { mutableStateOf<String?>(null) }
    // Reverse layout anchors the bottom while streaming; stable keys retain a reader's position.
    LaunchedEffect(lastUser) { if (lastUser != null) list.scrollToItem(0) }
    fun copy(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GEXOR response", text))
    }
    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (chat.latest == null) {
                Column(Modifier.align(Alignment.Center).padding(GexorSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
                    Text("How can I help you?", style = MaterialTheme.typography.headlineSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            } else {
                LazyColumn(state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = GexorSpacing.lg, vertical = GexorSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(GexorSpacing.md)) {
                    val latest = chat.latest
                    if (latest != null) item(key = latest.id) {
                        TurnView(latest, chat, busy, liveReady, ::copy) { detailsId = latest.id }
                    }
                    items(chat.past.asReversed(), key = { it.id }) { turn ->
                        TurnView(turn, chat, false, liveReady, ::copy) { detailsId = turn.id }
                    }
                }
                if (!atLatest) FilledTonalIconButton(onClick = { scope.launch { list.scrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(GexorSpacing.sm)
                        .semantics { contentDescription = "Jump to latest message" }) { GexorIcon(GexorGlyph.DOWN) }
            }
        }
        if (chat.live && !liveReady) TextButton(onClick = openIntegration, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Check Gemini key in AI integration")
        }
        OutlinedTextField(value = chat.draft, onValueChange = chat::edit,
            modifier = Modifier.fillMaxWidth().padding(horizontal = GexorSpacing.md)
                .semantics { contentDescription = "Message" },
            placeholder = { Text("Ask anything…") }, minLines = 1, maxLines = 6,
            shape = MaterialTheme.shapes.extraLarge,
            trailingIcon = {
                FilledIconButton(onClick = { if (busy) chat.stop() else chat.send() },
                    enabled = busy || (chat.canSend && (!chat.live || liveReady)), shape = CircleShape,
                    modifier = Modifier.padding(end = GexorSpacing.xs).size(GexorSpacing.touchTarget)
                        .semantics { contentDescription = if (busy) "Stop" else "Send" }) {
                    GexorIcon(if (busy) GexorGlyph.STOP else GexorGlyph.SEND)
                }
            })
        Spacer(Modifier.height(GexorSpacing.sm))
    }
    val details = detailsId?.let { id -> chat.latest?.takeIf { it.id == id } ?: chat.past.find { it.id == id } }
    if (details != null) ReplyDetails(details, chat.headers, { detailsId = null }) { id ->
        detailsId = null
        chat.openChat(id)
    }
}

@Composable
private fun TurnView(turn: ChatTurn, chat: ChatState, busy: Boolean, liveReady: Boolean,
    copy: (String) -> Unit, details: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(Modifier.fillMaxWidth(0.84f).wrapContentWidth(Alignment.End),
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                SelectionContainer { Text(turn.prompt, Modifier.padding(horizontal = GexorSpacing.md, vertical = GexorSpacing.sm)) }
            }
        }
        if (turn.reply.text.isNotEmpty()) SelectionContainer { MarkdownText(turn.reply.text) }
        val status = when (turn.reply.phase) {
            Phase.SENDING -> if (chat.live) "Waiting for Gemini…" else "Preparing…"
            Phase.STREAMING -> "Generating…"
            Phase.CANCELED -> "Stopped"
            Phase.INTERRUPTED -> "Interrupted"
            Phase.FAILED -> turn.reply.detail ?: "Response failed. Retry or send another message."
            else -> ""
        }
        if (status.isNotEmpty()) Text(status, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = if (turn.reply.phase == Phase.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        val current = chat.latest?.id == turn.id
        if (current && chat.canRetry) {
            chat.headers.filter { it.id in turn.choices }.forEach { header ->
                TextButton(onClick = { chat.chooseSource(header.id) }) { Text(header.title) }
            }
        }
        Row {
            if (!busy && turn.reply.text.isNotEmpty()) IconButton(onClick = { copy(turn.reply.text) },
                modifier = Modifier.semantics { contentDescription = "Copy response" }) { GexorIcon(GexorGlyph.COPY) }
            if (current && chat.canRetry && (!chat.live || liveReady)) IconButton(onClick = chat::retry,
                modifier = Modifier.semantics { contentDescription = "Retry response" }) { GexorIcon(GexorGlyph.RETRY) }
            IconButton(onClick = details, modifier = Modifier.semantics { contentDescription = "Reply details" }) {
                GexorIcon(GexorGlyph.MORE)
            }
        }
    }
}
