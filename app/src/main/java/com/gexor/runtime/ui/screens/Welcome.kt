package com.gexor.runtime.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.gexor.runtime.provider.Phase
import com.gexor.runtime.provider.Role as MessageRole
import com.gexor.runtime.ui.components.Brand

@Composable
fun Welcome(chat: ChatState, modifier: Modifier = Modifier) {
    val stream by chat.stream.collectAsState()
    val busy = stream.phase == Phase.SENDING || stream.phase == Phase.STREAMING
    val scroll = rememberScrollState()
    LaunchedEffect(chat.messages.size, stream.text) { scroll.scrollTo(scroll.maxValue) }
    Column(modifier) {
        Text("Offline demo · No external AI", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
            verticalArrangement = if (chat.messages.isEmpty()) Arrangement.Center else Arrangement.Top) {
            if (chat.messages.isEmpty()) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Brand() }
                Text("Write your first message", Modifier.align(Alignment.CenterHorizontally))
            }
            for (message in chat.messages) {
                Text(if (message.role == MessageRole.USER) "You" else "GEXOR · Demo", style = MaterialTheme.typography.labelLarge)
                Text(message.text, Modifier.padding(bottom = 16.dp))
            }
            if (stream.text.isNotEmpty()) {
                Text("GEXOR · Demo", style = MaterialTheme.typography.labelLarge)
                Text(stream.text)
            }
            val status = when (stream.phase) {
                Phase.SENDING -> "Preparing demo…"
                Phase.STREAMING -> "Generating demo…"
                Phase.CANCELED -> "Stopped"
                Phase.FAILED -> "Demo failed. You can send another message."
                else -> ""
            }
            if (status.isNotEmpty()) Text(status, Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        HorizontalDivider()
        OutlinedTextField(
            value = chat.draft,
            onValueChange = chat::edit,
            modifier = Modifier.fillMaxWidth().padding(12.dp).semantics { contentDescription = "Message" },
            placeholder = { Text("Message…") },
            minLines = 1,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            trailingIcon = {
                Button(
                    onClick = { if (busy) chat.stop() else chat.send() },
                    enabled = busy || chat.draft.isNotBlank(),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(if (busy) "Stop" else "Send")
                }
            }
        )
    }
}
