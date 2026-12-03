package com.gexor.runtime.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.gexor.runtime.provider.*
import kotlinx.coroutines.*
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

    fun edit(text: String) { draft = text.take(4000) }

    fun send() {
        if (!canSend) return
        val previous = stream.value.text
        if (previous.isNotEmpty()) messages = messages + Message(Role.ASSISTANT, previous)
        messages = (messages + Message(Role.USER, draft)).takeLast(19)
        draft = ""
        session.start(provider, ProviderRequest(UUID.randomUUID().toString(), "offline-demo", messages.takeLast(19)))
    }

    fun stop() { session.stop() }
    fun requestNewChat() { confirmDiscard = hasContent }
    fun keepDraft() { confirmDiscard = false }
    fun discard() {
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
