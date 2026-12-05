package com.gexor.runtime.provider

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.takeWhile

enum class Phase { IDLE, SENDING, STREAMING, COMPLETED, FAILED, CANCELED, INTERRUPTED }
data class StreamState(val phase: Phase = Phase.IDLE, val text: String = "", val detail: String? = null, val usage: TokenUsage? = null)

/** The owner calls start/stop on the same dispatcher as scope (Main in the app). */
class StreamSession(
    private val scope: CoroutineScope,
    private val onChange: (StreamState) -> Unit = {},
    private val betweenWords: suspend () -> Unit = { delay(32) }
) {
    private val current = MutableStateFlow(StreamState())
    val state = current.asStateFlow()
    private var active: Job? = null
    private val buffer = StringBuilder()
    private var usage: TokenUsage? = null
    private var lastPublish = 0L
    private companion object { const val MAX_OUTPUT_CHARS = 32768 }

    fun start(provider: AIProvider, request: ProviderRequest, wordByWord: Boolean = false, onCompleted: () -> Unit = {}) {
        if (active != null) return
        val task = scope.launch(start = CoroutineStart.LAZY) {
            val self = coroutineContext.job
            try {
                provider.stream(request).takeWhile { event ->
                    if (active !== self) return@takeWhile false
                    when (event) {
                        is StreamEvent.Delta -> {
                            val remaining = MAX_OUTPUT_CHARS - buffer.length
                            val chunk = event.text.take(remaining)
                            if (wordByWord) appendWords(chunk) else appendChunk(chunk)
                            if (event.text.length > remaining) {
                                finish(Phase.FAILED, "Reply reached the display limit.")
                                false
                            } else true
                        }
                        is StreamEvent.Usage -> { usage = event.counts; true }
                        is StreamEvent.Problem -> {
                            finish(Phase.FAILED, event.detail)
                            false
                        }
                        StreamEvent.Completed, StreamEvent.Failed -> {
                            if (event == StreamEvent.Completed) onCompleted()
                            finish(if (event == StreamEvent.Completed) Phase.COMPLETED else Phase.FAILED)
                            false
                        }
                    }
                }.collect {}
                if (active === self) finish(Phase.FAILED) // Ended without a terminal event.
            } catch (cancel: CancellationException) {
                if (active === self) finish(Phase.CANCELED)
                throw cancel
            } catch (_: Exception) {
                if (active === self) finish(Phase.FAILED)
            }
        }
        buffer.setLength(0)
        usage = null
        lastPublish = 0L
        publish(StreamState(Phase.SENDING))
        active = task
        task.start()
    }

    // A single SSE delta may hold several paragraphs. Pace new words even when the
    // terminal event is already queued. Only revealed text enters the session buffer.
    private suspend fun appendWords(chunk: String) {
        var start = 0
        var afterSpace = buffer.lastOrNull()?.isWhitespace() == true
        for (index in chunk.indices) {
            val space = chunk[index].isWhitespace()
            if (!space && afterSpace) {
                publishSegment(chunk, start, index)
                if (buffer.isNotEmpty()) betweenWords()
                start = index
            }
            afterSpace = space
        }
        publishSegment(chunk, start, chunk.length)
    }

    private fun publishSegment(chunk: String, start: Int, end: Int) {
        if (start == end) return
        buffer.append(chunk, start, end)
        publish(StreamState(Phase.STREAMING, buffer.toString()))
    }

    private fun appendChunk(chunk: String) {
        buffer.append(chunk)
        val now = System.nanoTime()
        if (current.value.phase != Phase.STREAMING || now - lastPublish >= 40_000_000L) {
            publish(StreamState(Phase.STREAMING, buffer.toString()))
            lastPublish = now
        }
    }

    fun stop() {
        val task = active ?: return
        finish(Phase.CANCELED)
        task.cancel()
    }

    private fun publish(value: StreamState) {
        current.value = value
        onChange(value)
    }

    fun restore(value: StreamState) {
        reset()
        current.value = value
    }

    fun reset() {
        stop()
        buffer.setLength(0)
        current.value = StreamState()
    }

    private fun finish(phase: Phase, detail: String? = null) {
        active = null
        publish(StreamState(phase, if (phase == Phase.CANCELED) current.value.text else buffer.toString(), detail, usage))
    }
}
