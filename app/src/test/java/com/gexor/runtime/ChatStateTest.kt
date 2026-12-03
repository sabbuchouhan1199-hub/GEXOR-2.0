package com.gexor.runtime

import com.gexor.runtime.ui.screens.ChatState
import com.gexor.runtime.provider.*
import kotlinx.coroutines.runBlocking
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
    @Test fun offlineProviderEmitsDeltasAndCompletion() = runBlocking {
        val events = OfflineProvider().stream(ProviderRequest("test", "offline-demo", listOf(Message(Role.USER,"hello")))).toList()
        assertTrue(events.dropLast(1).all { it is StreamEvent.Delta })
        assertEquals(StreamEvent.Completed, events.last())
    }
}
