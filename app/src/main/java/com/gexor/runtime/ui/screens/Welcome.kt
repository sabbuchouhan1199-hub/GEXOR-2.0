package com.gexor.runtime.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gexor.runtime.ui.components.Brand

@Composable
fun Welcome(chat: ChatState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Brand()
            Spacer(Modifier.height(16.dp))
            Text("Write your first message", style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text("You can compose a draft here. AI integration is coming later.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column {
                HorizontalDivider()
                if (chat.showUnavailable) {
                    Text("AI integration is unavailable. Your message is still in the editor.",
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = chat.draft, onValueChange = chat::edit,
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Message" },
                        placeholder = { Text("Message…") }, maxLines = 3,
                        shape = RoundedCornerShape(16.dp))
                    Button(onClick = chat::send, enabled = chat.canSend,
                        modifier = Modifier.heightIn(min = 52.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Send") }
                }
            }
        }
    }
}
