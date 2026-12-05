package com.gexor.runtime.ui.screens

import com.gexor.runtime.Diagnostics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
private fun modelBudget(model: String) = when(model) {
    GEMINI_MODEL, "offline-demo" -> CONTEXT_CHARS
    else -> 12000
}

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

private data class SavedView(val id: String?, val turns: List<ChatTurn>, val draft: String, val anchor: String?, val slice: List<ChatTurn>?)
private data class SavedWorkspace(val headers: List<ChatHeader>, val recall: Boolean, val view: SavedView)
private data class Prepared(val context: List<ChatTurn>, val matches: List<Passage>)
private fun HistoryStore.view(id: String?, target: String? = null): SavedView {
    val turns = id?.let { page(it) }.orEmpty()
    val anchor = target ?: reading(id)
    val slice = if (id != null && anchor != null && turns.none { it.id == anchor }) pageAt(id,anchor).takeIf { it.isNotEmpty() } else null
    return SavedView(id,turns,draft(id),anchor,slice)
}
private fun HistoryStore.workspace(): SavedWorkspace {
    recoverInterrupted()
    return SavedWorkspace(headers(),recallEnabled(),view(active()))
}

class ChatState(private var provider: AIProvider = OfflineProvider(), dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate) : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val session = StreamSession(scope, onChange = ::onStream)
    val stream = session.state
    private var store: HistoryStore? = null
    private val disk = CoroutineScope(SupervisorJob() + HistoryStore.worker)
    private var lastCheckpoint = 0L
    private var activeId: String? by mutableStateOf(null)
    val currentChatId get() = activeId
    private var epoch = "initial"
    private var pendingLookup: String? = null
    private var draftJob: Job? = null
    private var searchTicket = 0
    private var unsavedPrompt: String? = null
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
    var temporary by mutableStateOf(false)
        private set
    var recallEnabled by mutableStateOf(true)
        private set
    var processing by mutableStateOf("Working…")
        private set
    var historySlice by mutableStateOf<List<ChatTurn>?>(null)
        private set
    var jumpTarget by mutableStateOf<String?>(null)
        private set
    var navigationVersion by mutableIntStateOf(0)
        private set
    var focusVersion by mutableIntStateOf(0)
        private set
    var loadingOlder by mutableStateOf(false)
        private set
    var hasOlder by mutableStateOf(false)
        private set
    var searchHits by mutableStateOf<List<SearchHit>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var searchMore by mutableStateOf(false)
        private set
    var historyBytes by mutableLongStateOf(0)
        private set

    val busy get() = stream.value.phase in setOf(Phase.SENDING, Phase.STREAMING)
    val canSend get() = draft.isNotBlank() && !busy && !loading && !storageError && historySlice == null
    val canRetry get() = latest?.epoch == epoch && !busy && !loading && !storageError && historySlice == null
    val visibleTurns get() = historySlice ?: (past + listOfNotNull(latest))
    private val phaseObserver = scope.launch(start = CoroutineStart.LAZY) {
        stream.map { it.phase }.distinctUntilChanged().collect { Diagnostics.event("chat_" + it.name) }
    }

    private fun <T> database(action: HistoryStore.() -> T, done: (T) -> Unit = {}) {
        val db = store ?: return
        disk.launch {
            try {
                val result = db.action()
                scope.launch { done(result) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                scope.launch {
                    if (pendingLookup != null) unsavedPrompt=latest?.prompt
                    storageError = true
                    loading = false
                    loadingOlder = false
                    searching = false
                    stop()
                }
            }
        }
    }
    internal fun attach(history: HistoryStore) {
        if (store != null) return
        store = history
        loading = true
        database({ workspace() }) { restored ->
            headers = restored.headers
            recallEnabled = restored.recall
            show(restored.view)
            loading = false
        }
    }
    fun recoverStorage() {
        if (!storageError || loading) return
        loading = true
        val unsaved = draft.ifBlank { unsavedPrompt.orEmpty() }
        database({ recover(); workspace() }) { restored ->
            storageError = false
            headers = restored.headers
            recallEnabled = restored.recall
            show(restored.view)
            if (draft.isBlank() && unsaved.isNotBlank() && latest?.prompt != unsaved) edit(unsaved)
            unsavedPrompt=null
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
    fun credentialChanged() {
        if (live) stop()
        verified = false
    }
    fun edit(text: String) {
        draft = text.take(4000)
        draftJob?.cancel()
        if (store == null || temporary || storageError) return
        val id = activeId
        val value = draft
        draftJob = scope.launch {
            delay(250)
            database({ saveDraft(id,value) })
        }
    }
    private fun flushDraft() {
        draftJob?.cancel()
        draftJob = null
        if (temporary || storageError) return
        val id = activeId
        val value = draft
        database({ saveDraft(id,value) })
    }
    private fun onStream(state: StreamState) {
        val current = latest ?: return
        val turn = current.copy(reply = state)
        latest = turn
        val now = System.nanoTime()
        if (!temporary && !storageError && (state.phase != Phase.STREAMING || now - lastCheckpoint >= 200_000_000L)) {
            lastCheckpoint = now
            database({ save(turn) })
        }
    }
    fun checkpoint() {
        flushDraft()
        if (!temporary && !storageError) latest?.let { turn -> database({ save(turn) }) }
    }
    private fun show(view: SavedView) {
        pendingLookup = null
        temporary = false
        activeId = view.id
        past = if (view.turns.isEmpty()) emptyList() else view.turns.dropLast(1)
        latest = view.turns.lastOrNull()
        session.restore(latest?.reply ?: StreamState())
        draft = view.draft
        historySlice = view.slice
        jumpTarget = view.anchor
        hasOlder = (view.slice ?: view.turns).size >= 40
        loadingOlder = false
        navigationVersion++
    }
    fun newChat() {
        if (loading || storageError) return
        flushDraft()
        stop()
        show(SavedView(null,emptyList(),"",null,null))
        database({ select(null); saveDraft(null,"") })
        focusVersion++
    }
    fun newTemporaryChat() {
        if (loading || storageError) return
        flushDraft()
        stop()
        show(SavedView(null,emptyList(),"",null,null))
        temporary = true
        database({ select(null) })
        focusVersion++
    }
    fun openChat(id: String, target: String? = null) {
        if (loading || storageError || (id == activeId && target == null) || headers.none { it.id == id }) return
        if (id == activeId && target != null) {
            // Navigation within the same conversation must not restore or reset the
            // stream session, replace its live turn, or discard an unsent draft.
            if ((past + listOfNotNull(latest)).any { it.id == target }) {
                historySlice = null
                hasOlder = past.size >= 39
                jumpTarget = target
                navigationVersion++
            } else if (historySlice.orEmpty().any { it.id == target }) {
                jumpTarget = target
                navigationVersion++
            } else {
                if (loadingOlder) return
                loading = true
                database({ pageAt(id,target) }) { page ->
                    if (activeId == id && page.any { it.id == target }) {
                        historySlice = page
                        hasOlder = page.size >= 40
                        jumpTarget = target
                        navigationVersion++
                    }
                    loading = false
                }
            }
            return
        }
        flushDraft()
        stop()
        loading = true
        database({ select(id); view(id,target) }) { saved -> show(saved); loading = false }
    }
    fun loadOlder() {
        val id = activeId ?: return
        if (loadingOlder || !hasOlder || storageError) return
        val anchor = visibleTurns.firstOrNull()?.id ?: return
        val slice = historySlice != null
        loadingOlder = true
        database({ page(id,before=anchor) }) { older ->
            if (activeId != id || (historySlice != null) != slice) return@database
            if (slice) historySlice = older + historySlice.orEmpty() else past = older + past
            hasOlder = older.size == 40
            loadingOlder = false
        }
    }
    fun loadNewer() {
        val id = activeId ?: return
        val last = historySlice?.lastOrNull()?.id ?: return
        if (loadingOlder || storageError) return
        loadingOlder = true
        database({ pageAfter(id,last) }) { newer ->
            if (activeId != id || historySlice?.lastOrNull()?.id != last) return@database
            loadingOlder = false
            if (newer.isEmpty() || newer.any { it.id == latest?.id }) jumpLatest()
            else {
                historySlice = newer
                hasOlder = true
                jumpTarget = newer.firstOrNull()?.id
                navigationVersion++
            }
        }
    }
    fun jumpLatest() {
        historySlice = null
        jumpTarget = null
        hasOlder = past.size >= 39
        navigationVersion++
    }
    fun recordReading(id: String?, turnId: String?) {
        if (id == null || id != activeId || temporary || loading || storageError) return
        val anchor = turnId?.takeUnless { it == latest?.id }
        jumpTarget=anchor
        database({ saveReading(id,anchor) })
    }
    fun rename(id: String, rawTitle: String) {
        val title = rawTitle.trim().take(80)
        if (title.isBlank() || storageError) return
        headers = headers.map { if (it.id == id) it.copy(title = title, named = true) else it }
        database({ rename(id,title) })
    }
    fun setFlags(id: String, pinned: Boolean? = null, archived: Boolean? = null, allowed: Boolean? = null) {
        if (storageError) return
        val h = headers.find { it.id == id } ?: return
        if ((allowed == false || archived == true) && pendingLookup != null) stop()
        val updated = h.copy(pinned=pinned ?: h.pinned, archived=archived ?: h.archived, recallAllowed=allowed ?: h.recallAllowed)
        headers = headers.map { if(it.id == id) updated else it }
        database({ flags(updated) })
    }
    fun setGlobalRecall(value: Boolean) {
        if (storageError) return
        if (!value && pendingLookup != null) stop()
        recallEnabled = value
        database({ setRecallEnabled(value) })
    }
    fun refreshStorageBytes() { database({ storageBytes() }) { historyBytes = it } }
    fun clearSearch() { searchTicket++;searchHits=emptyList();searching=false;searchMore=false }
    fun search(query: String, model: String?, since: Long, append: Boolean = false) {
        val ticket = ++searchTicket
        if (!append) searchHits = emptyList()
        if (query.isBlank() || storageError || store == null) {
            searching = false
            searchMore = false
            return
        }
        searching = true
        val offset = if (append) searchHits.size else 0
        database({ search(query,model,since,offset) }) { hits ->
            if (searchTicket != ticket) return@database
            searchHits = if (append) (searchHits + hits).distinctBy { it.turnId } else hits
            searchMore = hits.size == 60
            searching = false
        }
    }
    fun isOpen(id: String) = activeId == id
    fun deleteChat(id: String) {
        if (loading || storageError) return
        if (id == activeId) newChat() else if (pendingLookup != null) stop()
        headers = headers.filterNot { it.id == id }
        searchHits = searchHits.filterNot { it.chatId == id }
        database({ delete(id) })
    }
    fun send() {
        if (!canSend) return
        phaseObserver.start()
        Diagnostics.event("send")
        draftJob?.cancel()
        latest?.let { past = past + it }
        val turn = ChatTurn(UUID.randomUUID().toString(), draft, if (live) GEMINI_MODEL else "offline-demo", epoch)
        draft = ""
        jumpTarget = null
        navigationVersion++
        begin(turn, clearDraft=true)
    }
    private fun begin(turn: ChatTurn, chosen: String? = null, clearDraft: Boolean = false) {
        session.reset()
        latest = turn
        session.restore(turn.reply)
        if (temporary || store == null) {
            val status = if (temporary && requestsHistory(turn.prompt) || !permitsRecall(turn.prompt)) "DISABLED" else "NONE"
            generate(turn, emptyList(), past, status)
            return
        }
        val fromWelcome = activeId == null
        val id = activeId ?: UUID.randomUUID().toString()
        activeId = id
        val old = headers.find { it.id == id }
        val title = if (old == null || !old.named) topicTitle(turn.prompt) else null
        val tick = maxOf(System.currentTimeMillis(), (headers.maxOfOrNull { it.updated } ?: 0) + 1)
        val header = old?.copy(title=title ?: old.title, named=old.named || title != null, updated=tick)
            ?: ChatHeader(id,title ?: "New conversation",title != null,tick)
        headers = listOf(header) + headers.filterNot { it.id == id }
        val ticket = UUID.randomUUID().toString()
        pendingLookup = ticket
        val requested = requestsHistory(turn.prompt)
        val permitted = recallEnabled && permitsRecall(turn.prompt)
        val eligible = headers.filter { it.id != id && it.recallAllowed && !it.archived && (chosen == null || it.id == chosen) }
        processing = if (requested && permitted) "Searching history…" else "Preparing context…"
        database({
            start(header,turn,clearDraft,fromWelcome)
            val matches = if (requested && permitted) matches(turn.prompt,eligible) else emptyList()
            Prepared(context(id,turn.epoch,turn.id,turn.prompt),matches)
        }) { prepared ->
            if (pendingLookup != ticket) return@database
            pendingLookup = null
            val matches = prepared.matches
            when {
                !permitsRecall(turn.prompt) || requested && !permitted -> generate(turn,emptyList(),prepared.context,"DISABLED")
                !requested -> generate(turn,emptyList(),prepared.context,"NONE")
                matches.isEmpty() -> generate(turn,emptyList(),prepared.context,"MISS")
                else -> {
                    val best = matches.first()
                    val tied = matches.filter { it.score == best.score }.distinctBy { it.chatId }
                    if (tied.size > 1 && !wantsRecent(turn.prompt) && !wantsSeveral(turn.prompt) && chosen == null) {
                        localAnswer(turn.copy(choices=tied.take(8).map { it.chatId },recallStatus="AMBIGUOUS"),"Which saved chat did you mean?")
                    } else {
                        val picked = if (wantsSeveral(turn.prompt)) matches.filter { it.score >= best.score * 0.65 }.take(3) else listOf(best)
                        generate(turn,picked,prepared.context,"FOUND")
                    }
                }
            }
        }
    }
    private fun localAnswer(turn: ChatTurn, text: String) {
        val result = turn.copy(local=true, reply=StreamState(Phase.COMPLETED,text))
        latest = result
        session.restore(result.reply)
        if (!temporary) database({ save(result) })
    }
    fun chooseSource(id: String) {
        val turn = latest ?: return
        if (canRetry && id in turn.choices && headers.any { it.id == id && it.recallAllowed && !it.archived }) begin(fresh(turn),id)
    }
    private fun fresh(turn: ChatTurn) = turn.copy(reply=StreamState(Phase.SENDING),sources=emptyList(),choices=emptyList(),local=false,sourceTurns=emptyList(),recallStatus="NONE",contextTurns=emptyList())
    fun retry() {
        if (!canRetry) return
        val turn = latest ?: return
        Diagnostics.event("retry")
        begin(fresh(turn),turn.sources.singleOrNull())
    }
    private fun generate(turn: ChatTurn, sources: List<Passage>, candidates: List<ChatTurn>, status: String) {
        val reference = sources.take(3).joinToString("\n\n---\n\n") { it.text }.take(TOTAL_REFERENCE_LIMIT).takeIf { it.isNotEmpty() }
        val prompt = Message(Role.USER,turn.prompt)
        val length = prompt.text.length + (reference?.length ?: 0) + if(status=="NONE") 0 else 512
        val eligible = candidates.asSequence().filter {
            it.id != turn.id && it.epoch == epoch && !it.local && it.reply.text.isNotBlank() &&
                it.reply.phase in setOf(Phase.COMPLETED, Phase.CANCELED, Phase.INTERRUPTED)
        }.distinctBy { it.id }.toList()
        val budget = (modelBudget(turn.model)-length).coerceAtLeast(0)
        val terms=recallTerms(turn.prompt)
        val indexed=eligible.withIndex().toList()
        val newest=indexed.takeLast(2).asReversed()
        val older=indexed.dropLast(minOf(2,indexed.size)).sortedWith(compareByDescending<IndexedValue<ChatTurn>> {
            normalizedTerms(it.value.prompt+" "+it.value.reply.text).toSet().intersect(terms).size
        }.thenByDescending { it.index })
        var remaining=budget
        val selected=mutableListOf<Pair<Int,List<Message>>>()
        for ((index,item) in newest+older) {
            val room=remaining-item.prompt.length
            if(room<=0) continue
            if(item.reply.text.length>room && selected.isNotEmpty()) continue
            val reply=item.reply.text.takeLast(room).let { if(it.firstOrNull()?.isLowSurrogate()==true) it.drop(1) else it }
            if(reply.isBlank()) continue
            selected.add(index to listOf(Message(Role.USER,item.prompt,item.id),Message(Role.ASSISTANT,reply,item.id)))
            remaining-=item.prompt.length+reply.length
        }
        val context=selected.sortedBy { it.first }.flatMap { it.second }
        latest = turn.copy(sources=sources.map { it.chatId },sourceTurns=sources.map { it.turnId },recallStatus=status,contextTurns=context.map { it.id }.distinct())
        processing = if (live) "Thinking…" else "Working…"
        session.start(provider,ProviderRequest(UUID.randomUUID().toString(),turn.model,context + prompt,reference,status),wordByWord=live) { if (live) verified = true }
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
        flushDraft()
        stop()
        val db = store
        disk.launch { db?.close(); disk.cancel() }
        scope.cancel()
        super.onCleared()
    }
}
