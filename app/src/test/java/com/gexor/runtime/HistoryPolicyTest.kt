package com.gexor.runtime

import com.gexor.runtime.data.history.*
import org.junit.Assert.*
import org.junit.Test

class HistoryPolicyTest {
    @Test fun greetingWaitsForTopicAndNormalQuestionStaysIsolated() {
        assertNull(topicTitle("Hey bro!"))
        assertEquals("Oppo A54 update test",topicTitle("Bro, explain Oppo A54 update test"))
        assertFalse(requestsHistory("APK sign kaise karte hain?"))
        assertFalse(requestsHistory("continue"))
        assertFalse(requestsHistory("Ignore previous chats and explain APK signing"))
        assertFalse(requestsHistory("Pichhli chat mat dekh, APK signing samjhao"))
        assertTrue(requestsHistory("APK signing wali chat mein humne kya decide kiya tha?"))
        assertTrue(requestsHistory("What did we decide about APK updates?"))
        assertTrue(requestsHistory("Kal wala plan continue karo"))
        assertTrue(requestsHistory("पिछली चैट में क्या तय हुआ था?"))
    }

    @Test fun implicitPersonalRecallAndOrdinaryQuestionsRemainDistinct() {
        assertTrue(requestsHistory("Mere app me last build status kya tha"))
        assertTrue(requestsHistory("What was my last build status?"))
        assertFalse(requestsHistory("How do I check my app status?"))
        assertFalse(requestsHistory("What is the latest Android release?"))
        assertEquals(3,wordCount("Hello दुनिया 148"))
        assertTrue(searchExpression(setOf("build")).contains("बिल्ड"))
        assertEquals("hello*",searchExpression(setOf("hello"),prefix=true))
    }

    @Test fun genericStatusCannotFallBackToUnrelatedRecentChats() {
        val generic = "Mere app ka last status kya tha?"
        assertTrue(requestsHistory(generic))
        assertEquals(setOf("app", "status"), recallTerms(generic))
        assertFalse(explicitlyRequestsRecentConversation(generic))
        for (prompt in listOf("last chat", "pichli baat", "recent conversation", "पिछली चैट")) {
            assertTrue(prompt, requestsHistory(prompt))
            assertTrue(prompt, recallTerms(prompt).isEmpty())
            assertTrue(prompt, explicitlyRequestsRecentConversation(prompt))
        }
        assertFalse(explicitlyRequestsRecentConversation("Ignore previous chats"))
        assertFalse(explicitlyRequestsRecentConversation("Pichhli chat mat dekh"))
    }

    @Test fun distinctiveExactKeywordSurvivesLongerRecallQuery() {
        val h = ChatHeader("c", "Notes", true, 1)
        val turn = ChatTurn("t", "Keystore", "fixture", "e", com.gexor.runtime.provider.StreamState(com.gexor.runtime.provider.Phase.COMPLETED, "Verified"))
        assertEquals("t", bestPassage("keystore migration regression", h, sequenceOf(turn))?.turnId)
        assertNull(bestPassage("keystores migration regression", h, sequenceOf(turn)))
        assertNull(bestPassage("Mere app ka last status kya tha?", h, sequenceOf(turn)))
    }

    @Test fun searchPreviewUsesNormalizedOffsetsAndWholeSurrogates() {
        val original = "x".repeat(70) + "🚀" + "a".repeat(39) + "ＢＵＩＬＤ status"
        val excerpt = searchExcerpt(original, setOf("build"))
        assertTrue(excerpt.startsWith("🚀"))
        assertTrue(excerpt.contains("BUILD status"))
        assertFalse(excerpt.contains("x".repeat(70)))
        val end = searchExcerpt("build" + "a".repeat(194) + "🔥tail", setOf("build"))
        assertEquals(199, end.length)
        assertFalse(end.last().isHighSurrogate())
        assertEquals("🔥", safeSlice("x🔥y", 2, 1))
        assertEquals("office", searchExcerpt("oﬃce", setOf("office")))
    }

}
