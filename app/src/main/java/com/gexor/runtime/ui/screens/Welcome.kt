package com.gexor.runtime.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import com.gexor.runtime.data.history.wordCount
import androidx.compose.ui.semantics.*
import com.gexor.runtime.provider.Phase
import com.gexor.runtime.data.history.ChatTurn
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.theme.GexorSpacing
import kotlinx.coroutines.launch

@Composable
fun Welcome(chat: ChatState, modifier: Modifier = Modifier, liveReady: Boolean = true, autoFocus: Boolean = false, onAutoFocused: () -> Unit = {}, showKeyWarning: Boolean = true, openIntegration: () -> Unit = {}) {
    val stream by chat.stream.collectAsState()
    val busy = stream.phase == Phase.SENDING || stream.phase == Phase.STREAMING
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    val visible = chat.visibleTurns
    LaunchedEffect(autoFocus,chat.focusVersion) {
        if (autoFocus && chat.historySlice == null) {
            delay(120)
            requester.requestFocus()
            keyboard?.show()
            onAutoFocused()
        }
    }
    val atLatest by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 } }
    val lastUser = chat.latest?.id
    var detailsId by remember { mutableStateOf<String?>(null) }
    // Reverse layout anchors the bottom while streaming; stable keys retain a reader's position.
    LaunchedEffect(chat.navigationVersion,lastUser) {
        val target = chat.jumpTarget
        if (visible.isNotEmpty()) list.scrollToItem(visible.asReversed().indexOfFirst { it.id == target }.coerceAtLeast(0))
    }
    LaunchedEffect(chat.currentChatId,chat.navigationVersion) {
        val id=chat.currentChatId
        snapshotFlow { list.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String }.collectLatest { key ->
            delay(300)
            if (key != null && key != "older") chat.recordReading(id,key)
        }
    }
    fun copy(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GEXOR response", text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
    Column(modifier) {
        if (chat.temporary) Text("Temporary chat · Not saved or recalled",Modifier.padding(horizontal=GexorSpacing.md),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if (chat.historySlice != null) Row(Modifier.fillMaxWidth().padding(horizontal=GexorSpacing.md),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=chat::jumpLatest) { Text("Back to latest") }
            if (busy) TextButton(onClick=chat::stop) { Text("Stop") }
            TextButton(onClick=chat::loadNewer,enabled=!chat.loadingOlder) { Text("Newer messages") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().pointerInput(focus,keyboard) {
            awaitEachGesture {
                val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Final)
                val up=waitForUpOrCancellation(pass=PointerEventPass.Final)
                if(!down.isConsumed && up != null && !up.isConsumed) {
                    focus.clearFocus()
                    keyboard?.hide()
                }
            }
        }) {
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
                    items(visible.asReversed(),key={it.id}) { turn ->
                        TurnView(turn,chat,busy && chat.latest?.id==turn.id,liveReady,::copy) { detailsId=turn.id }
                    }
                    if(chat.hasOlder) item(key="older") {
                        TextButton(onClick=chat::loadOlder,enabled=!chat.loadingOlder) { Text(if(chat.loadingOlder) "Loading…" else "Load older messages") }
                    }
                }
                if (!atLatest && chat.historySlice == null) FilledTonalIconButton(onClick = { scope.launch { list.scrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(GexorSpacing.sm)
                        .semantics { contentDescription = "Jump to latest message" }) { GexorIcon(GexorGlyph.DOWN) }
            }
        }
        if (chat.live && showKeyWarning) TextButton(onClick = openIntegration, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Check Gemini key in AI integration")
        }
        if (chat.historySlice == null) OutlinedTextField(value = chat.draft, onValueChange = chat::edit,
            modifier = Modifier.fillMaxWidth().padding(horizontal = GexorSpacing.md)
                .focusRequester(requester).semantics { contentDescription = "Message" },
            placeholder = { Text("Ask anything…") }, minLines = 1, maxLines = 6,
            shape = MaterialTheme.shapes.extraLarge,
            trailingIcon = {
                Row(verticalAlignment=Alignment.CenterVertically) {
                if(chat.draft.isNotBlank()) {
                    val count=remember(chat.draft) { wordCount(chat.draft) }
                    val remaining=4000-chat.draft.length
                    Text(if(remaining<=200) "$remaining left" else "${count}w",Modifier.padding(horizontal=GexorSpacing.xs).semantics { contentDescription="$count words; $remaining characters remaining" },style=MaterialTheme.typography.labelSmall,color=if(remaining<=200)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                }
                FilledIconButton(onClick = { if (busy) chat.stop() else chat.send() },
                    enabled = busy || (chat.canSend && (!chat.live || liveReady)), shape = CircleShape,
                    modifier = Modifier.padding(end = GexorSpacing.xs).size(GexorSpacing.touchTarget)
                        .semantics { contentDescription = if (busy) "Stop" else "Send" }) {
                    GexorIcon(if (busy) GexorGlyph.STOP else GexorGlyph.SEND)
                }
                }
            })
        Spacer(Modifier.height(GexorSpacing.sm))
    }
    val details = detailsId?.let { id -> visible.find { it.id == id } }
    if (details != null) ReplyDetails(details, chat.headers, chat.currentChatId, { detailsId = null }) { id,target ->
        detailsId = null
        chat.openChat(id,target)
    }
}

@Composable
private fun TurnView(turn: ChatTurn, chat: ChatState, busy: Boolean, liveReady: Boolean,
    copy: (String) -> Unit, details: () -> Unit) {
    var copyCount by remember(turn.id) { mutableIntStateOf(0) }
    var copied by remember(turn.id) { mutableStateOf(false) }
    LaunchedEffect(copyCount) {
        if (copyCount > 0) {
            copied = true
            delay(1500)
            copied = false
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(Modifier.fillMaxWidth(0.84f).wrapContentWidth(Alignment.End),
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                SelectionContainer { Text(turn.prompt, Modifier.padding(horizontal = GexorSpacing.md, vertical = GexorSpacing.sm)) }
            }
        }
        if (turn.reply.text.isNotEmpty()) SelectionContainer { MarkdownText(turn.reply.text) }
        val status = when (turn.reply.phase) {
            Phase.SENDING -> chat.processing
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
            if (!busy && turn.reply.text.isNotEmpty()) IconButton(onClick = { copy(turn.reply.text); copyCount++ },
                modifier = Modifier.semantics { contentDescription = if (copied) "Response copied" else "Copy response" }) {
                if (copied) Text("✓", style = MaterialTheme.typography.titleLarge) else GexorIcon(GexorGlyph.COPY)
            }
            if (current && chat.canRetry && (!chat.live || liveReady)) IconButton(onClick = chat::retry,
                modifier = Modifier.semantics { contentDescription = "Retry response" }) { GexorIcon(GexorGlyph.RETRY) }
            IconButton(onClick = details, modifier = Modifier.semantics { contentDescription = "Reply details" }) {
                GexorIcon(GexorGlyph.MORE)
            }
        }
    }
}
