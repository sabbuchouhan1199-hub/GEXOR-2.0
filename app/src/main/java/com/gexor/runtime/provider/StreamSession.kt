package com.gexor.runtime.provider

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.takeWhile

enum class Phase { IDLE, SENDING, STREAMING, COMPLETED, FAILED, CANCELED }
class StreamState(val phase: Phase = Phase.IDLE, val text: String = "", val detail: String? = null)

/** The owner calls start/stop on the same dispatcher as scope (Main in the app). */
class StreamSession(private val scope: CoroutineScope) {
    private val current = MutableStateFlow(StreamState())
    val state = current.asStateFlow()
    private var active: Job? = null
    private val buffer = StringBuilder()
    private var lastPublish = 0L
    private companion object { const val MAX_OUTPUT_CHARS = 32768 }

    fun start(provider: AIProvider, request: ProviderRequest, onCompleted: () -> Unit = {}) {
        if (active != null) return
        val task = scope.launch(start = CoroutineStart.LAZY) {
            val self = coroutineContext.job
            try {
                provider.stream(request).takeWhile { event ->
                    if (active !== self) return@takeWhile false
                    when (event) {
                        is StreamEvent.Delta -> {
                            val remaining = MAX_OUTPUT_CHARS - buffer.length
                            buffer.append(event.text.take(remaining))
                            val now = System.nanoTime()
                            if (event.text.length > remaining) {
                                finish(Phase.FAILED)
                                false
                            } else {
                                if (current.value.phase != Phase.STREAMING || now - lastPublish >= 40_000_000L) {
                                    current.value = StreamState(Phase.STREAMING, buffer.toString())
                                    lastPublish = now
                                }
                                true
                            }
                        }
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
        lastPublish = 0L
        current.value = StreamState(Phase.SENDING)
        active = task
        task.start()
    }

    fun stop() {
        val task = active ?: return
        finish(Phase.CANCELED)
        task.cancel()
    }

    fun reset() {
        stop()
        buffer.setLength(0)
        current.value = StreamState()
    }

    private fun finish(phase: Phase, detail: String? = null) {
        active = null
        current.value = StreamState(phase, buffer.toString(), detail)
    }
}
