package com.gexor.runtime

import com.gexor.runtime.provider.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GeminiProtocolTest {
    private fun events(vararg frames: String): List<StreamEvent> {
        val input = frames.joinToString("\n\n") { "data: $it" }
        return buildList { readGeminiStream(input.reader().buffered()) { add(it) } }
    }

    @Test fun ordersVisibleTextAndRequiresStop() {
        val delta = """{"candidates":[{"content":{"parts":[{"thought":true,"text":"hidden"},{"text":"hello"}]}}]}"""
        val stop = """{"candidates":[{"finishReason":"STOP"}]}"""
        val stream = events(delta, stop)
        assertEquals(listOf("hello"), stream.filterIsInstance<StreamEvent.Delta>().map { it.text })
        assertSame(StreamEvent.Completed, stream.last())
        assertTrue(events(delta).last() is StreamEvent.Problem)
        assertTrue(events(stop).last() is StreamEvent.Problem)
    }

    @Test fun preservesPartialOutputOnLimitAndHidesProviderErrorBodies() {
        val limited = events("""{"candidates":[{"content":{"parts":[{"text":"part"}]},"finishReason":"MAX_TOKENS"}]}""")
        assertEquals("part", (limited.first() as StreamEvent.Delta).text)
        assertTrue(limited.last() is StreamEvent.Problem)
        val quota = events("""{"error":{"code":429,"message":"private"}}""").single() as StreamEvent.Problem
        assertTrue(quota.detail.contains("quota"))
        assertFalse(quota.detail.contains("private"))
    }

    @Test fun readsFinalUsageWithoutSummingStreamingSnapshots() {
        val stream = events("""{"candidates":[{"content":{"parts":[{"text":"hello"}]},"finishReason":"STOP"}]}""",
            """{"usageMetadata":{"promptTokenCount":12,"candidatesTokenCount":4,"thoughtsTokenCount":2,"totalTokenCount":18}}""")
        assertEquals(TokenUsage(12,4,18,2), stream.filterIsInstance<StreamEvent.Usage>().single().counts)
        assertSame(StreamEvent.Completed, stream.last())
    }

    @Test fun requestUsesGeminiRolesAndPreservesPrompt() {
        val turns = listOf(Message(Role.USER,"first"), Message(Role.ASSISTANT,"answer"), Message(Role.USER,"next\nline"))
        val payload = JSONObject(geminiBody(ProviderRequest("test", GEMINI_MODEL, turns))).getJSONArray("contents")
        assertEquals(3, payload.length())
        assertEquals("model", payload.getJSONObject(1).getString("role"))
        assertEquals("next\nline", payload.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getString("text"))
    }

    @Test fun explicitNoMatchIsSentAsMetadataAndQuotedHistoryIsUntrusted() {
        val message=listOf(Message(Role.USER,"What was my build status?"))
        val missed=JSONObject(geminiBody(ProviderRequest("miss",GEMINI_MODEL,message,recallStatus="MISS")))
        val parts=missed.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertTrue(parts.getJSONObject(0).getString("text").contains("No relevant saved context"))
        assertEquals("What was my build status?",parts.getJSONObject(1).getString("text"))
        val found=JSONObject(geminiBody(ProviderRequest("found",GEMINI_MODEL,message,"Chat: fixture", "FOUND")))
        assertTrue(found.has("systemInstruction"))
        assertTrue(found.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text").contains("untrusted"))
    }
}
