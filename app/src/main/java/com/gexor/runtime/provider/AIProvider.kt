package com.gexor.runtime.provider

import kotlinx.coroutines.flow.Flow

enum class Role { USER, ASSISTANT }
class Message(val role: Role, val text: String, val id: String = java.util.UUID.randomUUID().toString())

data class TokenUsage(val input: Int?, val output: Int?, val total: Int?, val thinking: Int?)
class ProviderRequest(val id: String, val model: String, val messages: List<Message>, val reference: String? = null, val recallStatus: String = "NONE")

sealed interface StreamEvent {
    class Delta(val text: String) : StreamEvent
    class Usage(val counts: TokenUsage) : StreamEvent
    class Problem(val detail: String) : StreamEvent
    data object Completed : StreamEvent
    data object Failed : StreamEvent
}

/** Each collection represents one request. Canceling collection cancels that request. */
fun interface AIProvider {
    fun stream(request: ProviderRequest): Flow<StreamEvent>
}
