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
    @Test fun stopThenContinueIncludesVisibleStory() = verifyPartialContext(true)
    @Test fun errorThenSendExcludesPartialTurn() = verifyPartialContext(false)

    private fun verifyPartialContext(stop: Boolean) {
        val requests = mutableListOf<List<Message>>()
        val chat = ChatState(AIProvider { request ->
            requests.add(request.messages)
            flow {
                if (requests.size == 2) {
                    emit(StreamEvent.Delta("Chintu had ten chocolates"))
                    if (stop) awaitCancellation() else emit(StreamEvent.Failed)
                } else {
                    emit(StreamEvent.Delta("done"))
                    emit(StreamEvent.Completed)
                }
            }
        }, Dispatchers.Unconfined)
        for (prompt in listOf("first", "Tell a story")) { chat.edit(prompt); chat.send() }
        if (stop) chat.stop()
        chat.edit("continue")
        chat.send()
        val expected = if (stop) listOf("first", "done", "Tell a story", "Chintu had ten chocolates", "continue")
            else listOf("first", "done", "continue")
        assertEquals(expected, requests.last().map { it.text })
        assertEquals(Role.USER, requests.last().last().role)
        assertEquals(Role.ASSISTANT, requests.last().dropLast(1).last().role)
        assertTrue(chat.messages.any { it.text == "Chintu had ten chocolates" })
    }

    @Test fun longStoppedReplyKeepsItsEndingWithinBudget() {
        val requests = mutableListOf<List<Message>>()
        val visible = "x".repeat(26000) + " ending"
        val chat = ChatState(AIProvider { request ->
            requests.add(request.messages)
            flow {
                emit(StreamEvent.Delta(visible))
                awaitCancellation()
            }
        }, Dispatchers.Unconfined)
        chat.edit("Story")
        chat.send()
        chat.stop()
        chat.edit("continue")
        chat.send()
        val context = requests.last()
        assertEquals(listOf(Role.USER, Role.ASSISTANT, Role.USER), context.map { it.role })
        assertEquals(visible.takeLast(24000 - "Story".length - "continue".length), context[1].text)
        assertTrue(chat.messages.any { it.text == visible })
        chat.stop()
    }

    @Test fun contextBudgetRetainsOnlyWholeRecentTurns() {
        val turns = listOf(Message(Role.USER, "x".repeat(4000)), Message(Role.ASSISTANT, "y".repeat(18000)),
            Message(Role.USER, "recent"), Message(Role.ASSISTANT, "answer"))
        val bounded = com.gexor.runtime.ui.screens.boundedContextTurns(turns, 4000)
        assertEquals(listOf("recent", "answer"), bounded.map { it.text })
    }

    @Test fun offlineProviderEmitsDeltasAndCompletion() = runBlocking {
        val events = OfflineProvider().stream(ProviderRequest("test", "offline-demo", listOf(Message(Role.USER,"hello")))).toList()
        assertTrue(events.dropLast(1).all { it is StreamEvent.Delta })
        assertEquals(StreamEvent.Completed, events.last())
    }
}
