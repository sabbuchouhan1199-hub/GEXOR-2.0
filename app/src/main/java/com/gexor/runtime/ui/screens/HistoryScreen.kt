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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gexor.runtime.data.history.*
import com.gexor.runtime.provider.Phase
import com.gexor.runtime.provider.GEMINI_MODEL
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
fun HistoryScreen(chat: ChatState, welcome: () -> Unit, open: (String, String?) -> Unit) {
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var edited by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf<String?>(null) }
    var days by rememberSaveable { mutableIntStateOf(0) }
    var archive by rememberSaveable { mutableStateOf(false) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    var infoId by rememberSaveable { mutableStateOf<String?>(null) }
    val since = remember(days) { if (days == 0) 0L else System.currentTimeMillis() - days * 86_400_000L }
    LaunchedEffect(query, model, days) {
        chat.clearSearch()
        delay(250)
        chat.search(query, model, since)
    }
    LaunchedEffect(chat.headers.size) { chat.refreshStorageBytes() }
    val groups = remember(chat.headers,archive) {
        chat.headers.filter { it.archived == archive }.sortedWith(compareByDescending<ChatHeader> { it.pinned }.thenByDescending { it.updated })
            .groupBy { if(it.pinned) "Pinned" else historyDay(it.updated) }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it.take(300) }, Modifier.fillMaxWidth().padding(horizontal=GexorSpacing.md),
            label = { Text("Search all chats") }, singleLine = true)
        Row(Modifier.fillMaxWidth().padding(horizontal=GexorSpacing.md),horizontalArrangement=Arrangement.spacedBy(GexorSpacing.xs)) {
            if (query.isBlank()) {
                FilterChip(selected=archive,onClick={archive=!archive},label={Text(if(archive) "Archived" else "Active")})
                FilterChip(selected=privacy,onClick={privacy=!privacy},label={Text("History settings")})
            } else {
                HistoryFilter("Provider", listOf(null to "All", GEMINI_MODEL to "Gemini", "offline-demo" to "Offline demo"),model) { model=it }
                HistoryFilter("Date",listOf(0 to "Any time",7 to "Last 7 days",30 to "Last 30 days",365 to "Last year"),days) { days=it }
            }
        }
        if (privacy && query.isBlank()) {
            Surface(Modifier.fillMaxWidth().padding(horizontal=GexorSpacing.md),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(GexorSpacing.md),verticalArrangement=Arrangement.spacedBy(GexorSpacing.xs)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Automatic history recall",style=MaterialTheme.typography.titleSmall)
                            Text("Only relevant eligible saved chats are sent when requested.",style=MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked=chat.recallEnabled,onCheckedChange=chat::setGlobalRecall,modifier=Modifier.semantics { contentDescription="Automatic history recall switch" })
                    }
                    Text("Saved chats: " + chat.headers.size + " · Database: " + formatStorage(chat.historyBytes),style=MaterialTheme.typography.bodySmall)
                    Text("Archived and excluded chats remain manually searchable. Temporary chats are not stored or recalled. History is app-private; provider requests still leave the device.",style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (query.isNotBlank()) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(horizontal=GexorSpacing.md)) {
                items(chat.searchHits,key={it.turnId}) { hit ->
                    Surface(onClick={open(hit.chatId,hit.turnId)},modifier=Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(GexorSpacing.md),verticalArrangement=Arrangement.spacedBy(GexorSpacing.xs)) {
                            Text(hit.title,style=MaterialTheme.typography.titleMedium)
                            Text(highlight(hit.excerpt,query),style=MaterialTheme.typography.bodyMedium)
                            Text(historyDay(hit.updated),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider()
                }
                if (chat.searching) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                else if(chat.searchHits.isEmpty()) item { Text("No matching saved messages",Modifier.padding(GexorSpacing.md)) }
                else if(chat.searchMore) item { TextButton(onClick={chat.search(query,model,since,true)}) { Text("Load more results") } }
            }
        } else if(groups.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) { Text(if(archive) "No archived chats" else "No saved chats yet") }
        } else LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(horizontal=GexorSpacing.md)) {
            groups.forEach { (group,heads) ->
                item(key="group-$group") { Text(group,Modifier.padding(vertical=GexorSpacing.sm),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                items(heads,key={it.id}) { header ->
                    var menu by remember { mutableStateOf(false) }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Surface(onClick={open(header.id,null)},modifier=Modifier.weight(1f)) {
                            Column(Modifier.padding(GexorSpacing.md)) {
                                Text(header.title,style=MaterialTheme.typography.titleMedium)
                                if (!header.recallAllowed) Text("Excluded from recall",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Box {
                            IconButton(onClick={menu=true},modifier=Modifier.semantics { contentDescription="Chat options · " + header.title }) { GexorIcon(GexorGlyph.MORE) }
                            DropdownMenu(menu,{menu=false}) {
                                DropdownMenuItem(text={Text(if(header.pinned) "Unpin" else "Pin")},onClick={menu=false;chat.setFlags(header.id,pinned=!header.pinned)})
                                DropdownMenuItem(text={Text(if(header.archived) "Unarchive" else "Archive")},onClick={menu=false;chat.setFlags(header.id,archived=!header.archived)})
                                DropdownMenuItem(text={Text(if(header.recallAllowed) "Exclude from recall" else "Allow recall")},onClick={menu=false;chat.setFlags(header.id,allowed=!header.recallAllowed)})
                                DropdownMenuItem(text={Text("Chat information")},onClick={menu=false;infoId=header.id})
                                DropdownMenuItem(text={Text("Rename")},onClick={menu=false;edited=header.title;renameId=header.id})
                                DropdownMenuItem(text={Text("Delete")},onClick={menu=false;deleteId=header.id})
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    infoId?.let { id ->
        val header=chat.headers.find { it.id==id }
        if(header != null) AlertDialog(onDismissRequest={infoId=null},title={Text(header.title)},text={
            Column(verticalArrangement=Arrangement.spacedBy(GexorSpacing.sm)) {
                val format=DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm").withZone(ZoneId.systemDefault())
                Detail("Created",format.format(Instant.ofEpochMilli(header.created)))
                Detail("Last activity",format.format(Instant.ofEpochMilli(header.updated)))
                Detail("History recall",if(header.recallAllowed && !header.archived) "Eligible" else "Excluded")
                Text("Older migrated chats use their last recorded activity as the creation date.",style=MaterialTheme.typography.bodySmall)
            }
        },confirmButton={TextButton(onClick={infoId=null}) { Text("Close") }})
    }
    renameId?.let { id ->
        AlertDialog(onDismissRequest={renameId=null},title={Text("Rename chat")},
            text={OutlinedTextField(edited,{edited=it.take(80)},singleLine=true,label={Text("Chat title")})},
            confirmButton={TextButton(enabled=edited.isNotBlank(),onClick={chat.rename(id,edited);renameId=null}) { Text("Save") }},
            dismissButton={TextButton(onClick={renameId=null}) { Text("Cancel") }})
    }
    deleteId?.let { id ->
        AlertDialog(onDismissRequest={deleteId=null},title={Text("Delete this chat?")},
            text={Text("This removes the saved conversation and search index. Quotes already copied into other replies may remain.")},
            confirmButton={TextButton(onClick={val current=chat.isOpen(id);chat.deleteChat(id);deleteId=null;if(current)welcome()}) { Text("Delete") }},
            dismissButton={TextButton(onClick={deleteId=null}) { Text("Cancel") }})
    }
}

@Composable
private fun <T> HistoryFilter(name: String, options: List<Pair<T,String>>, selected: T, choose: (T)->Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick={expanded=true}) { Text(name + ": " + options.firstOrNull { it.first==selected }?.second.orEmpty()) }
        DropdownMenu(expanded,{expanded=false}) {
            options.forEach { (value,label) -> DropdownMenuItem(text={Text(label)},onClick={expanded=false;choose(value)}) }
        }
    }
}
private fun historyDay(time: Long): String {
    val date = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when(date) { today -> "Today";today.minusDays(1)->"Yesterday";else->date.format(DateTimeFormatter.ofPattern("dd MMM yyyy")) }
}
private fun formatStorage(bytes: Long): String = if(bytes < 1024*1024) (bytes/1024).toString()+" KiB" else String.format(java.util.Locale.ROOT,"%.1f MiB",bytes/(1024.0*1024))
@Composable
private fun highlight(value: String, query: String): androidx.compose.ui.text.AnnotatedString {
    val terms = queryTerms(normalizedTerms(query)).filter { it.isNotBlank() }.distinct().sortedByDescending { it.length }
    val regex = if(terms.isEmpty()) null else Regex(terms.joinToString("|") { Regex.escape(it) },RegexOption.IGNORE_CASE)
    val color = MaterialTheme.colorScheme.tertiaryContainer
    val foreground = MaterialTheme.colorScheme.onTertiaryContainer
    return buildAnnotatedString {
        var index=0
        regex?.findAll(value)?.forEach { match ->
            append(value.substring(index,match.range.first))
            withStyle(SpanStyle(background=color,color=foreground)) { append(match.value) }
            index=match.range.last+1
        }
        append(value.substring(index))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyDetails(turn: ChatTurn, headers: List<ChatHeader>, currentChatId: String?, close: () -> Unit, open: (String,String?) -> Unit) {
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
            HorizontalDivider()
            Text("Context details",style=MaterialTheme.typography.titleMedium)
            Detail("History recall",when(turn.recallStatus) {
                "FOUND" -> "Relevant context found"
                "MISS" -> "No match"
                "DISABLED" -> "Not permitted"
                "AMBIGUOUS" -> "Clarification required"
                else -> if(turn.sources.isNotEmpty()) "Used saved chat" else "Not requested"
            })
            Detail("Earlier turns included",turn.contextTurns.size.toString())
            if (currentChatId != null) turn.contextTurns.forEachIndexed { index, id ->
                TextButton(onClick={open(currentChatId,id)}) { Text("Earlier turn " + (index+1)) }
            }
            if (turn.sources.isNotEmpty()) {
                HorizontalDivider()
                Text("Used chats", style = MaterialTheme.typography.titleMedium)
                turn.sources.forEachIndexed { index,id ->
                    val header = headers.find { it.id == id }
                    if (header == null) Text("Deleted chat")
                    else TextButton(onClick = { open(id,turn.sourceTurns.getOrNull(index)) }) { Text(header.title); GexorIcon(GexorGlyph.NEXT) }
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
