package com.gexor.runtime

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import com.gexor.runtime.data.history.HistoryStore
import com.gexor.runtime.provider.*
import com.gexor.runtime.ui.screens.ChatState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class HistoryFlowTest {
    @Test fun actualRequestSeparatesOrdinaryAndRecalledChatsAndSurvivesReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = "chat-flow-" + UUID.randomUUID() + ".db"
        val calls = mutableListOf<ProviderRequest>()
        val fake = AIProvider { request ->
            calls.add(request)
            flowOf(StreamEvent.Delta("blue"), StreamEvent.Usage(TokenUsage(5,1,6,null)), StreamEvent.Completed)
        }
        suspend fun awaitReady(chat: ChatState) = withTimeout(8000) {
            while (chat.loading || chat.busy) delay(10)
            assertFalse(chat.storageError)
        }
        withContext(Dispatchers.Main) {
            var owner = ViewModelStore()
            fun create(): ChatState {
                val chat = ViewModelProvider.create(owner, ViewModelProvider.NewInstanceFactory())[ChatState::class]
                chat.configure(fake,true)
                chat.attach(HistoryStore(context,database))
                return chat
            }
            try {
                var chat = create()
                awaitReady(chat)
                chat.edit("APK signing settings")
                chat.send()
                awaitReady(chat)
                val original = chat.headers.single()
                chat.newChat()
                chat.edit("How does a signature work?")
                chat.send()
                awaitReady(chat)
                assertNull(calls.last().reference)
                assertEquals(1,calls.last().messages.size)
                chat.edit("What did we decide about APK signing?")
                chat.send()
                awaitReady(chat)
                assertTrue(calls.last().reference.orEmpty().contains("blue"))
                assertEquals(listOf(original.id),chat.latest!!.sources)
                val before = calls.size
                owner.clear()
                owner = ViewModelStore()
                chat = create()
                awaitReady(chat)
                assertEquals(before,calls.size)
                assertEquals(6,chat.latest!!.reply.usage?.total)
                chat.openChat(original.id)
                awaitReady(chat)
                chat.edit("continue")
                chat.send()
                awaitReady(chat)
                assertEquals(listOf("APK signing settings","blue","continue"),calls.last().messages.map { it.text })
                chat.selectLive(false)
                chat.selectLive(true)
                chat.edit("hello")
                chat.send()
                awaitReady(chat)
                assertEquals(listOf("hello"),calls.last().messages.map { it.text })
            } finally {
                owner.clear()
                withContext(HistoryStore.worker) { context.deleteDatabase(database) }
            }
        }
        Unit
    }
}
