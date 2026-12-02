package com.gexor.runtime

import com.gexor.runtime.ui.screens.ChatState
import org.junit.Assert.*
import org.junit.Test

class ChatStateTest {
    private val chat = ChatState()

    @Test fun whitespaceCannotSendButStillRequiresDiscardConfirmation() {
        chat.edit(" \n ")
        chat.send()
        assertFalse(chat.canSend)
        assertFalse(chat.showUnavailable)
        chat.requestNewChat()
        assertTrue(chat.confirmDiscard)
    }

    @Test fun repeatedSendPreservesExactDraftAndEditClearsFeedback() {
        val original = "  Hello\nGEXOR  "
        chat.edit(original)
        repeat(2) { chat.send() }
        assertTrue(chat.showUnavailable)
        assertEquals(original, chat.draft)
        chat.edit("changed")
        assertFalse(chat.showUnavailable)
    }

    @Test fun newChatOnlyClearsAfterConfirmation() {
        chat.edit("keep me")
        chat.send()
        chat.requestNewChat()
        chat.keepDraft()
        assertFalse(chat.confirmDiscard)
        assertEquals("keep me", chat.draft)
        assertTrue(chat.showUnavailable)
        chat.requestNewChat()
        chat.discard()
        assertEquals("", chat.draft)
        assertFalse(chat.showUnavailable)
        chat.requestNewChat()
        assertFalse(chat.confirmDiscard)
    }
}
