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
import androidx.compose.ui.unit.dp
import com.gexor.runtime.provider.Phase
import com.gexor.runtime.provider.Role as MessageRole
import com.gexor.runtime.ui.components.*
import com.gexor.runtime.ui.theme.GexorSpacing
import kotlinx.coroutines.launch

@Composable
fun Welcome(chat: ChatState, modifier: Modifier = Modifier) {
    val stream by chat.stream.collectAsState()
    val busy = stream.phase == Phase.SENDING || stream.phase == Phase.STREAMING
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val atLatest by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 } }
    val lastUser = chat.messages.lastOrNull { it.role == MessageRole.USER }?.id
    // Reverse layout anchors the bottom while streaming; stable keys retain a reader's position.
    LaunchedEffect(lastUser) { if (lastUser != null) list.scrollToItem(0) }
    fun copy(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GEXOR response", text))
    }
    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (chat.messages.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(GexorSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
                    Brand()
                    Text("Welcome.", style = MaterialTheme.typography.displaySmall)
                    Text("What are we exploring today?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = GexorSpacing.lg, vertical = GexorSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(GexorSpacing.lg)) {
                    if (stream.phase != Phase.IDLE) {
                        item(key = "current-response") {
                            AssistantResponse(stream.text, if (stream.text.isNotEmpty() && !busy) ({ copy(stream.text) }) else null,
                                if (chat.canRetry) chat::retry else null)
                            val status = when (stream.phase) {
                                Phase.SENDING -> "Preparing demo…"
                                Phase.STREAMING -> "Generating demo…"
                                Phase.CANCELED -> "Stopped"
                                Phase.FAILED -> "Demo failed. Retry or send another message."
                                else -> ""
                            }
                            if (status.isNotEmpty()) Text(status,
                                Modifier.padding(top = GexorSpacing.sm).semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (stream.phase == Phase.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    items(chat.messages.asReversed(), key = { it.id }) { message ->
                        if (message.role == MessageRole.USER) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Surface(Modifier.fillMaxWidth(0.84f), shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.secondaryContainer) {
                                    SelectionContainer { Text(message.text, Modifier.padding(GexorSpacing.md), style = MaterialTheme.typography.bodyLarge) }
                                }
                            }
                        } else AssistantResponse(message.text, { copy(message.text) }, null)
                    }
                }
                if (!atLatest) FilledTonalIconButton(onClick = { scope.launch { list.scrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(GexorSpacing.sm)
                        .semantics { contentDescription = "Jump to latest message" }) { GexorIcon(GexorGlyph.DOWN) }
            }
        }
        OutlinedTextField(value = chat.draft, onValueChange = chat::edit,
            modifier = Modifier.fillMaxWidth().padding(horizontal = GexorSpacing.md)
                .semantics { contentDescription = "Message" },
            placeholder = { Text("Ask anything…") }, minLines = 1, maxLines = 6,
            shape = MaterialTheme.shapes.extraLarge,
            trailingIcon = {
                FilledIconButton(onClick = { if (busy) chat.stop() else chat.send() },
                    enabled = busy || chat.draft.isNotBlank(), shape = CircleShape,
                    modifier = Modifier.padding(end = GexorSpacing.xs).size(GexorSpacing.touchTarget)
                        .semantics { contentDescription = if (busy) "Stop" else "Send" }) {
                    GexorIcon(if (busy) GexorGlyph.STOP else GexorGlyph.SEND)
                }
            })
        Text("Offline demo · No external AI", Modifier.align(Alignment.CenterHorizontally)
            .padding(vertical = GexorSpacing.sm), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AssistantResponse(text: String, copy: (() -> Unit)?, retry: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(GexorSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GexorSpacing.sm)) {
            Icon(androidx.compose.ui.res.painterResource(com.gexor.runtime.R.drawable.brand_mark), null, Modifier.size(28.dp))
            Text("GEXOR · Demo", style = MaterialTheme.typography.labelLarge)
        }
        if (text.isNotEmpty()) SelectionContainer { MarkdownText(text) }
        if (copy != null || retry != null) Row {
            if (copy != null) IconButton(onClick = copy, modifier = Modifier.size(GexorSpacing.touchTarget)
                .semantics { contentDescription = "Copy response" }) { GexorIcon(GexorGlyph.COPY) }
            if (retry != null) IconButton(onClick = retry, modifier = Modifier.size(GexorSpacing.touchTarget)
                .semantics { contentDescription = "Retry response" }) { GexorIcon(GexorGlyph.RETRY) }
        }
    }
}
