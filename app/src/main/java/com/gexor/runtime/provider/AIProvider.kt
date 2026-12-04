package com.gexor.runtime.provider

import kotlinx.coroutines.flow.Flow

enum class Role { USER, ASSISTANT }
class Message(val role: Role, val text: String) {
    val id: String = java.util.UUID.randomUUID().toString()
}
class ProviderRequest(val id: String, val model: String, val messages: List<Message>)

sealed interface StreamEvent {
    class Delta(val text: String) : StreamEvent
    class Problem(val detail: String) : StreamEvent
    data object Completed : StreamEvent
    data object Failed : StreamEvent
}

/** Each collection represents one request. Canceling collection cancels that request. */
fun interface AIProvider {
    fun stream(request: ProviderRequest): Flow<StreamEvent>
}
