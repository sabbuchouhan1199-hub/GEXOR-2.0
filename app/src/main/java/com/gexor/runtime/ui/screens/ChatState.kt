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

class ChatState : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val session = StreamSession(scope)
    val stream = session.state
    private val provider = OfflineProvider()
    var draft by mutableStateOf("")
        private set
    var messages by mutableStateOf<List<Message>>(emptyList())
        private set
    var confirmDiscard by mutableStateOf(false)
        private set
    val busy get() = stream.value.phase in listOf(Phase.SENDING, Phase.STREAMING)
    val canSend get() = draft.isNotBlank() && !busy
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
        messages = (messages + Message(Role.USER, draft)).takeLast(19)
        draft = ""
        session.start(provider, ProviderRequest(UUID.randomUUID().toString(), "offline-demo", messages.takeLast(19)))
    }

    fun stop() { Diagnostics.event("stop"); session.stop() }
    fun requestNewChat() { confirmDiscard = hasContent }
    fun keepDraft() { Diagnostics.event("keep_chat"); confirmDiscard = false }
    fun discard() {
        Diagnostics.event("discard_chat")
        session.stop()
        session.reset()
        messages = emptyList()
        draft = ""
        confirmDiscard = false
    }
    override fun onCleared() {
        session.stop()
        scope.cancel()
        super.onCleared()
    }
}
