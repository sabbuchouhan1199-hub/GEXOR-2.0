package com.gexor.runtime

import com.gexor.runtime.ui.screens.ChatState
import com.gexor.runtime.provider.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import org.junit.Assert.*
import org.junit.Test

class ChatStateTest {
    @Test fun whitespaceCannotSendButRequiresConfirmation() {
        val chat = ChatState()
        chat.edit(" \n ")
        chat.send()
        assertFalse(chat.canSend)
        chat.requestNewChat()
        assertTrue(chat.confirmDiscard)
    }
    @Test fun draftBoundAndDiscard() {
        val chat = ChatState()
        chat.edit("x".repeat(5000))
        assertEquals(4000, chat.draft.length)
        chat.requestNewChat()
        chat.keepDraft()
        assertFalse(chat.confirmDiscard)
        assertEquals(4000, chat.draft.length)
        chat.discard()
        assertEquals("", chat.draft)
    }
    @Test fun stopThenSendExcludesPartialTurn() = verifyPartialContext(true)
    @Test fun errorThenSendExcludesPartialTurn() = verifyPartialContext(false)

    private fun verifyPartialContext(stop: Boolean) {
        val requests = mutableListOf<List<Message>>()
        val chat = ChatState(AIProvider { request ->
            requests.add(request.messages)
            flow {
                if (requests.size == 2) {
                    emit(StreamEvent.Delta("partial"))
                    if (stop) awaitCancellation() else emit(StreamEvent.Failed)
                } else {
                    emit(StreamEvent.Delta("done"))
                    emit(StreamEvent.Completed)
                }
            }
        }, Dispatchers.Unconfined)
        for (prompt in listOf("first", "interrupted")) { chat.edit(prompt); chat.send() }
        if (stop) chat.stop()
        chat.edit("next")
        chat.send()
        assertEquals(listOf("first", "done", "next"), requests.last().map { it.text })
        assertTrue(chat.messages.any { it.text == "partial" })
    }

    @Test fun contextBudgetRetainsOnlyWholeRecentTurns() {
        val turns = listOf(Message(Role.USER, "x".repeat(4000)), Message(Role.ASSISTANT, "y".repeat(18000)),
            Message(Role.USER, "recent"), Message(Role.ASSISTANT, "answer"))
        val bounded = com.gexor.runtime.ui.screens.boundedCompletedTurns(turns, 4000)
        assertEquals(listOf("recent", "answer"), bounded.map { it.text })
    }

    @Test fun offlineProviderEmitsDeltasAndCompletion() = runBlocking {
        val events = OfflineProvider().stream(ProviderRequest("test", "offline-demo", listOf(Message(Role.USER,"hello")))).toList()
        assertTrue(events.dropLast(1).all { it is StreamEvent.Delta })
        assertEquals(StreamEvent.Completed, events.last())
    }
}
