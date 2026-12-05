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
}
