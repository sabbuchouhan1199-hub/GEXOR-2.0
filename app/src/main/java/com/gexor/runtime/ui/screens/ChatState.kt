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
    private val session = StreamSession(scope)
    val stream = session.state
    private var contextTurns = emptyList<Message>()
    private var lastPrompt: Message? = null
    var draft by mutableStateOf("")
        private set
    var messages by mutableStateOf<List<Message>>(emptyList())
        private set
    var confirmDiscard by mutableStateOf(false)
        private set
    val busy get() = stream.value.phase in listOf(Phase.SENDING, Phase.STREAMING)
    val canSend get() = draft.isNotBlank() && !busy
    val canRetry get() = lastPrompt != null && !busy && stream.value.phase in listOf(Phase.COMPLETED, Phase.FAILED, Phase.CANCELED)
    val hasContent get() = draft.isNotEmpty() || messages.isNotEmpty()

    private val phaseObserver = scope.launch(start = CoroutineStart.LAZY) {
        stream.map { it.phase }.distinctUntilChanged().collect { Diagnostics.event("chat_" + it.name) }
    }

    fun edit(text: String) { draft = text.take(4000) }

    fun send() {
        if (!canSend) return
        phaseObserver.start()
        Diagnostics.event("send")
        val previous = stream.value.text
        if (previous.isNotEmpty()) messages = messages + Message(Role.ASSISTANT, previous)
        val prompt = Message(Role.USER, draft)
        val prior = lastPrompt
        if (prior != null) {
            val reply = when (stream.value.phase) {
                Phase.COMPLETED -> previous
                Phase.CANCELED -> {
                    // Keep the stopping point even when a long visible reply exceeds the budget.
                    val capacity = CONTEXT_CHARS - prompt.text.length - prior.text.length
                    val tail = previous.takeLast(capacity)
                    if (tail.firstOrNull()?.isLowSurrogate() == true) tail.drop(1) else tail
                }
                else -> ""
            }
            if (reply.isNotBlank()) {
                contextTurns = (contextTurns + prior + Message(Role.ASSISTANT, reply)).takeLast(18)
            }
        }
        messages = (messages + prompt).takeLast(19)
        lastPrompt = prompt
        draft = ""
        contextTurns = boundedContextTurns(contextTurns, prompt.text.length)
        startPrompt(prompt)
    }

    /** Replace only the latest response; never append another user turn or reuse partial output. */
    fun retry() {
        if (!canRetry) return
        val prompt = lastPrompt ?: return
        Diagnostics.event("retry")
        startPrompt(prompt)
    }

    var live by mutableStateOf(false)
        private set
    var verified by mutableStateOf(false)
        private set
    private val offline = provider
    private var gemini: AIProvider? = null

    fun configure(geminiProvider: AIProvider, selected: Boolean) {
        gemini = geminiProvider
        selectLive(selected)
    }

    fun selectLive(value: Boolean) {
        if (live == value) return
        session.stop()
        val previous = stream.value.text
        if (previous.isNotEmpty()) messages = messages + Message(Role.ASSISTANT, previous)
        session.reset()
        lastPrompt = null
        contextTurns = emptyList()
        live = value
        provider = if (value) requireNotNull(gemini) else offline
    }

    fun credentialChanged() {
        if (live) session.stop()
        verified = false
    }

    private fun startPrompt(prompt: Message) {
        session.start(provider, ProviderRequest(UUID.randomUUID().toString(), if (live) GEMINI_MODEL else "offline-demo", contextTurns + prompt), wordByWord = live) {
            if (live) verified = true
        }
    }

    fun stop() { Diagnostics.event("stop"); session.stop() }
    fun requestNewChat() { confirmDiscard = hasContent }
    fun keepDraft() { Diagnostics.event("keep_chat"); confirmDiscard = false }
    fun discard() {
        Diagnostics.event("discard_chat")
        session.stop()
        session.reset()
        messages = emptyList()
        contextTurns = emptyList()
        lastPrompt = null
        draft = ""
        confirmDiscard = false
    }
    override fun onCleared() {
        session.stop()
        scope.cancel()
        super.onCleared()
    }
}
