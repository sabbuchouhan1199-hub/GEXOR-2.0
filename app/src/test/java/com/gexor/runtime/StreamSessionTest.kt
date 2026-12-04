package com.gexor.runtime

import com.gexor.runtime.provider.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class StreamSessionTest {
    private val request = ProviderRequest("test-id", "test-model", listOf(Message(Role.USER, " hello ")))

    @Test fun orderedDeltasAndOneTerminalResult() = runBlocking {
        val session = StreamSession(this)
        val provider = AIProvider { received ->
            assertSame(request, received)
            flowOf(StreamEvent.Delta("a"), StreamEvent.Delta(" b"), StreamEvent.Completed,
                StreamEvent.Delta("late"), StreamEvent.Failed)
        }
        session.start(provider, request)
        yield()
        assertEquals(Phase.COMPLETED, session.state.value.phase)
        assertEquals("a b", session.state.value.text)
    }

    @Test fun stopCancelsProducerAndPreservesPartialAcrossDuplicateStart() = runBlocking {
        val session = StreamSession(this)
        var collections = 0
        var canceled = false
        val provider = AIProvider {
            flow {
                collections++
                emit(StreamEvent.Delta("partial"))
                try { awaitCancellation() } finally { canceled = true }
            }
        }
        session.start(provider, request)
        session.start(provider, request)
        yield()
        assertEquals(Phase.STREAMING, session.state.value.phase)
        session.stop()
        yield()
        assertTrue(canceled)
        assertEquals(1, collections)
        assertEquals(Phase.CANCELED, session.state.value.phase)
        assertEquals("partial", session.state.value.text)
        session.start(AIProvider { flowOf(StreamEvent.Completed) }, request)
        yield()
        assertEquals(Phase.COMPLETED, session.state.value.phase)
        assertEquals("", session.state.value.text)
    }

    @Test fun oversizedOutputStopsAndPreservesBoundedPartial() = runBlocking {
        val session = StreamSession(this)
        session.start(AIProvider { flowOf(StreamEvent.Delta("x".repeat(40000)), StreamEvent.Completed) }, request)
        yield()
        assertEquals(Phase.FAILED, session.state.value.phase)
        assertEquals(32768, session.state.value.text.length)
    }

    @Test fun failedEventsExceptionsAndTruncatedStreamsKeepPartialText() = runBlocking {
        val session = StreamSession(this)
        val streams = listOf(
            flowOf(StreamEvent.Delta("part"), StreamEvent.Failed, StreamEvent.Completed),
            flow { emit(StreamEvent.Delta("part")); error("synthetic failure") },
            flowOf(StreamEvent.Delta("part"))
        )
        for (stream in streams) {
            session.start(AIProvider { stream }, request)
            yield()
            assertEquals(Phase.FAILED, session.state.value.phase)
            assertEquals("part", session.state.value.text)
        }
    }
}
