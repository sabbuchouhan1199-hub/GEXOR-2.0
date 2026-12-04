package com.gexor.runtime

import com.gexor.runtime.provider.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class WordStreamTest {
    private val request = ProviderRequest("fixture", "fixture", emptyList())

    @Test fun fastPacketsRevealWordsBeforeCompletionAndKeepExactText() = runBlocking {
        val next = Channel<Unit>(Channel.RENDEZVOUS)
        val session = StreamSession(this) { next.receive() }
        val done = CompletableDeferred<Unit>()
        session.start(AIProvider {
            flowOf(StreamEvent.Delta("Peh"), StreamEvent.Delta("la  दूसरा\nteesra"), StreamEvent.Completed)
        }, request, wordByWord = true) { done.complete(Unit) }
        yield()
        assertEquals("Pehla  ", session.state.value.text)
        assertEquals(Phase.STREAMING, session.state.value.phase)
        assertFalse(done.isCompleted)
        next.send(Unit)
        yield()
        assertEquals("Pehla  दूसरा\n", session.state.value.text)
        next.send(Unit)
        done.await()
        assertEquals("Pehla  दूसरा\nteesra", session.state.value.text)
        assertEquals(Phase.COMPLETED, session.state.value.phase)
    }

    @Test fun stopDiscardsBufferedWordsAndQueuedCompletion() = runBlocking {
        val session = StreamSession(this) { kotlinx.coroutines.awaitCancellation() }
        session.start(AIProvider { flowOf(StreamEvent.Delta("one two three"), StreamEvent.Completed) },
            request, wordByWord = true)
        yield()
        session.stop()
        yield()
        assertEquals("one ", session.state.value.text)
        assertEquals(Phase.CANCELED, session.state.value.phase)
    }
}
