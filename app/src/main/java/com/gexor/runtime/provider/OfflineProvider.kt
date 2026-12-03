package com.gexor.runtime.provider

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/** Deterministic local demonstration, not a language model. */
class OfflineProvider : AIProvider {
    override fun stream(request: ProviderRequest) = flow<StreamEvent> {
        for (chunk in listOf("This is ", "a simulated ", "GEXOR response. ", "No message was sent to an external provider.")) {
            delay(350)
            emit(StreamEvent.Delta(chunk))
        }
        emit(StreamEvent.Completed)
    }
}
