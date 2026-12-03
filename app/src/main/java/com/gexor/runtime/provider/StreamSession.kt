package com.gexor.runtime.provider

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.takeWhile

enum class Phase { IDLE, SENDING, STREAMING, COMPLETED, FAILED, CANCELED }
class StreamState(val phase: Phase = Phase.IDLE, val text: String = "")

/** The owner calls start/stop on the same dispatcher as scope (Main in the app). */
class StreamSession(private val scope: CoroutineScope) {
    private val current = MutableStateFlow(StreamState())
    val state = current.asStateFlow()
    private var active: Job? = null

    fun start(provider: AIProvider, request: ProviderRequest) {
        if (active != null) return
        val task = scope.launch(start = CoroutineStart.LAZY) {
            val self = coroutineContext.job
            try {
                provider.stream(request).takeWhile { event ->
                    if (active !== self) return@takeWhile false
                    when (event) {
                        is StreamEvent.Delta -> {
                            current.value = StreamState(Phase.STREAMING, current.value.text + event.text)
                            true
                        }
                        StreamEvent.Completed, StreamEvent.Failed -> {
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
        current.value = StreamState()
    }

    private fun finish(phase: Phase) {
        active = null
        current.value = StreamState(phase, current.value.text)
    }
}
