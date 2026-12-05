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
        assertTrue(requestsHistory("APK signing wali chat mein humne kya decide kiya tha?"))
        assertTrue(requestsHistory("What did we decide about APK updates?"))
        assertTrue(requestsHistory("Kal wala plan continue karo"))
        assertTrue(requestsHistory("पिछली चैट में क्या तय हुआ था?"))
    }
}
