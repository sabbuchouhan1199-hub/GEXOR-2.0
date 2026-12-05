package com.gexor.runtime.provider

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/** Deterministic local demonstration, not a language model. */
class OfflineProvider : AIProvider {
    override fun stream(request: ProviderRequest) = flow<StreamEvent> {
        if (request.recallStatus == "MISS" || request.recallStatus == "DISABLED") {
            emit(StreamEvent.Delta(if (request.recallStatus == "MISS") "No relevant saved conversation was found." else "Saved-chat retrieval is disabled."))
            emit(StreamEvent.Completed)
            return@flow
        }
        if (request.reference != null) {
            emit(StreamEvent.Delta("From your saved chat:\n" + request.reference))
            emit(StreamEvent.Completed)
            return@flow
        }
        for (chunk in listOf("This is ", "a simulated ", "GEXOR response. ", "No message was sent to an external provider.")) {
            delay(350)
            emit(StreamEvent.Delta(chunk))
        }
        emit(StreamEvent.Completed)
    }
}
