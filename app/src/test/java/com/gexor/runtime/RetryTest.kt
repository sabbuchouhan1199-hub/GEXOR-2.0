package com.gexor.runtime

import com.gexor.runtime.provider.*
import com.gexor.runtime.ui.screens.ChatState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import org.junit.Assert.*
import org.junit.Test

class RetryTest {
    @Test fun retriesLatestWithoutAddingTurnsAndPreservesDraft() {
        val requests = mutableListOf<List<Message>>()
        val chat = ChatState(AIProvider { request ->
            requests.add(request.messages)
            flow {
                emit(StreamEvent.Delta("answer " + requests.size))
                emit(StreamEvent.Completed)
            }
        }, Dispatchers.Unconfined)
        assertFalse(chat.canRetry)
        chat.edit("first"); chat.send()
        chat.edit("second"); chat.send()
        chat.edit("draft"); chat.retry()
        assertEquals(requests[1].map { it.text }, requests[2].map { it.text })
        assertEquals(2, chat.past.size + listOfNotNull(chat.latest).size)
        assertEquals("draft", chat.draft)
        assertEquals("answer 3", chat.stream.value.text)
        chat.send()
        assertEquals(listOf("first","answer 1","second","answer 3","draft"), requests.last().map { it.text })
        chat.newChat()
        assertFalse(chat.canRetry)
    }
}
