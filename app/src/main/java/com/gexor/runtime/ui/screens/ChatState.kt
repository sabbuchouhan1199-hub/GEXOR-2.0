package com.gexor.runtime.ui.screens

import com.gexor.runtime.Diagnostics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.gexor.runtime.provider.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collect
import com.gexor.runtime.data.history.*
import java.util.UUID

private const val CONTEXT_CHARS = 24000

internal fun boundedContextTurns(turns: List<Message>, promptLength: Int): List<Message> {
    val budget = (CONTEXT_CHARS - promptLength).coerceAtLeast(0)
    var used = 0
    var start = turns.size
    while (start >= 2) {
        val cost = turns[start - 2].text.length + turns[start - 1].text.length
        if (cost > budget - used) break
        used += cost
        start -= 2
    }
    return turns.subList(start, turns.size).toList()
}

class ChatState(private var provider: AIProvider = OfflineProvider(), dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val session = StreamSession(scope, onChange = ::onStream)
    val stream = session.state
    private var store: HistoryStore? = null
    private val disk = CoroutineScope(SupervisorJob() + HistoryStore.worker)
    private var lastCheckpoint = 0L
    private var activeId: String? = null
    private var epoch = "initial"
    private var pendingLookup: String? = null
    private val offline = provider
    private var gemini: AIProvider? = null
    var draft by mutableStateOf("")
        private set
    var headers by mutableStateOf<List<ChatHeader>>(emptyList())
        private set
    var past by mutableStateOf<List<ChatTurn>>(emptyList())
        private set
    var latest by mutableStateOf<ChatTurn?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var storageError by mutableStateOf(false)
        private set
    var live by mutableStateOf(false)
        private set
    var verified by mutableStateOf(false)
        private set
    val busy get() = stream.value.phase in setOf(Phase.SENDING, Phase.STREAMING)
    val canSend get() = draft.isNotBlank() && !busy && !loading && !storageError
    val canRetry get() = latest?.epoch == epoch && !busy && !loading && !storageError
    private val phaseObserver = scope.launch(start = CoroutineStart.LAZY) {
        stream.map { it.phase }.distinctUntilChanged().collect { Diagnostics.event("chat_" + it.name) }
    }

    private fun <T> database(action: HistoryStore.() -> T, done: (T) -> Unit = {}) {
        val db = store ?: return
        disk.launch {
            try {
                val result = db.action()
                scope.launch { done(result) }
            } catch (_: Exception) {
                scope.launch { storageError = true; loading = false; stop() }
            }
        }
    }
    internal fun attach(history: HistoryStore) {
        if (store != null) return
        store = history
        loading = true
        database({ val id = active(); Triple(headers(), id, id?.let { turns(it) }.orEmpty()) }) { (list,id,turns) ->
            headers = list
            show(id,turns)
            loading = false
        }
    }
    fun configure(geminiProvider: AIProvider, selected: Boolean, selectionEpoch: String = "initial") {
        gemini = geminiProvider
        if (store == null) {
            epoch = selectionEpoch
            live = selected
            provider = if (selected) geminiProvider else offline
        }
    }
    fun selectLive(value: Boolean): String {
        if (live != value) {
            stop()
            live = value
            provider = if (value) requireNotNull(gemini) else offline
            epoch = UUID.randomUUID().toString()
        }
        return epoch
    }
    fun credentialChanged() { if (live) stop(); verified = false }
    fun edit(text: String) { draft = text.take(4000) }

    private fun onStream(state: StreamState) {
        val current = latest ?: return
        val turn = current.copy(reply = state)
        latest = turn
        val now = System.nanoTime()
        if (state.phase != Phase.STREAMING || now - lastCheckpoint >= 200_000_000L) {
            lastCheckpoint = now
            database({ save(turn) })
        }
    }
    fun checkpoint() { latest?.let { turn -> database({ save(turn) }) } }
    private fun show(id: String?, turns: List<ChatTurn>) {
        pendingLookup = null
        activeId = id
        past = if (turns.isEmpty()) emptyList() else turns.dropLast(1)
        latest = turns.lastOrNull()
        session.restore(latest?.reply ?: StreamState())
        draft = ""
    }
    fun newChat() {
        if (loading || storageError) return
        stop()
        show(null, emptyList())
        database({ select(null) })
    }
    fun openChat(id: String) {
        if (loading || storageError || id == activeId || headers.none { it.id == id }) return
        stop()
        loading = true
        database({ select(id); turns(id) }) { show(id,it); loading = false }
    }
    fun rename(id: String, rawTitle: String) {
        val title = rawTitle.trim().take(80)
        if (title.isBlank() || storageError) return
        headers = headers.map { if (it.id == id) it.copy(title = title, named = true) else it }
        database({ rename(id,title) })
    }
    fun isOpen(id: String) = activeId == id
    fun deleteChat(id: String) {
        if (loading || storageError) return
        if (id == activeId) newChat()
        // Invalidate a pending lookup before it can send a just-deleted source.
        else if (pendingLookup != null) stop()
        headers = headers.filterNot { it.id == id }
        database({ delete(id) })
    }
    fun send() {
        if (!canSend) return
        phaseObserver.start()
        Diagnostics.event("send")
        latest?.let { past = past + it }
        val turn = ChatTurn(UUID.randomUUID().toString(), draft, if (live) GEMINI_MODEL else "offline-demo", epoch)
        draft = ""
        begin(turn)
    }
    private fun begin(turn: ChatTurn, chosen: String? = null) {
        val id = activeId ?: UUID.randomUUID().toString()
        activeId = id
        val old = headers.find { it.id == id }
        val title = if (old == null || !old.named) topicTitle(turn.prompt) else null
        val tick = maxOf(System.currentTimeMillis(), (headers.firstOrNull()?.updated ?: 0) + 1)
        val header = ChatHeader(id, title ?: old?.title ?: "New conversation", old?.named == true || title != null, tick)
        headers = listOf(header) + headers.filterNot { it.id == id }
        session.reset()
        latest = turn
        session.restore(turn.reply)
        database({ start(header,turn) })
        if (store == null || !requestsHistory(turn.prompt)) {
            generate(turn,null)
            return
        }
        val ticket = UUID.randomUUID().toString()
        pendingLookup = ticket
        val eligible = headers.filterNot { it.id == id }.take(RECALL_LIMIT).filter { chosen == null || it.id == chosen }
        database({ matches(turn.prompt,eligible) }) { matches ->
            if (pendingLookup != ticket) return@database
            pendingLookup = null
            val top = matches.takeWhile { it.score == matches.first().score }
            when {
                top.isEmpty() -> localAnswer(turn, "No matching conversation in your last 10 chats. You can open an older one in Chat history.")
                top.size > 1 -> localAnswer(turn.copy(choices = top.map { it.chatId }), "Which saved chat did you mean?")
                else -> generate(turn,top.first())
            }
        }
    }
    private fun localAnswer(turn: ChatTurn, text: String) {
        val result = turn.copy(local = true, reply = StreamState(Phase.COMPLETED,text))
        latest = result
        session.restore(result.reply)
        database({ save(result) })
    }
    fun chooseSource(id: String) {
        val turn = latest ?: return
        if (canRetry && id in turn.choices && headers.any { it.id == id }) begin(fresh(turn),id)
    }
    private fun fresh(turn: ChatTurn) = turn.copy(reply = StreamState(Phase.SENDING), sources = emptyList(), choices = emptyList(), local = false)
    fun retry() {
        if (!canRetry) return
        val turn = latest ?: return
        Diagnostics.event("retry")
        begin(fresh(turn),turn.sources.singleOrNull())
    }
    private fun generate(turn: ChatTurn, source: Passage?) {
        val reference = source?.text
        val prompt = Message(Role.USER,turn.prompt)
        val length = prompt.text.length + (reference?.length ?: 0)
        val context = past.asReversed().asSequence().filter { it.epoch == epoch && !it.local && it.reply.text.isNotBlank() &&
            it.reply.phase in setOf(Phase.COMPLETED, Phase.CANCELED, Phase.INTERRUPTED) }.take(9).toList().asReversed().flatMap {
            val capacity = (CONTEXT_CHARS - length - it.prompt.length).coerceAtLeast(0)
            val reply = if (it.reply.phase == Phase.COMPLETED) it.reply.text else it.reply.text.takeLast(capacity).let { tail ->
                if (tail.firstOrNull()?.isLowSurrogate() == true) tail.drop(1) else tail
            }
            listOf(Message(Role.USER,it.prompt),Message(Role.ASSISTANT,reply))
        }
        latest = turn.copy(sources = listOfNotNull(source?.chatId))
        session.start(provider,ProviderRequest(UUID.randomUUID().toString(),turn.model,
            boundedContextTurns(context,length) + prompt, reference), wordByWord = live) { if (live) verified = true }
    }
    fun stop() {
        if (pendingLookup != null) {
            pendingLookup = null
            val state = StreamState(Phase.CANCELED)
            session.restore(state)
            onStream(state)
        } else if (busy) {
            Diagnostics.event("stop")
            session.stop()
        }
    }
    override fun onCleared() {
        stop()
        val db = store
        disk.launch { db?.close(); disk.cancel() }
        scope.cancel()
        super.onCleared()
    }
}
