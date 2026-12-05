package com.gexor.runtime

import androidx.test.platform.app.InstrumentationRegistry
import com.gexor.runtime.data.history.*
import com.gexor.runtime.provider.*
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class HistoryStoreTest {
    @Test fun coldRestoreRecoversVisiblePrefixAndUsageAndSearchesOldestChat() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "fixture-" + UUID.randomUUID() + ".db"
        try {
            HistoryStore(ctx,name).use { db ->
                for (index in 0..10) {
                    val id = index.toString()
                    db.start(ChatHeader(id,"Topic $index", true,index.toLong()),
                        ChatTurn("turn-$id","Token$index", "fixture","epoch", StreamState(Phase.COMPLETED,"answer")))
                }
                val turn = ChatTurn("latest","another question","fixture","epoch",StreamState(Phase.STREAMING,"visible"))
                db.start(db.headers().first(),turn)
                db.rename("10","Custom topic")
            }
            HistoryStore(ctx,name).use { db ->
                assertEquals("10",db.active())
                val turns = db.turns("10")
                assertEquals(2,turns.size)
                assertEquals(StreamState(Phase.INTERRUPTED,"visible"),turns.last().reply)
                assertEquals("Custom topic",db.headers().first().title)
                db.recoverInterrupted()
                assertEquals("0",db.matches("Token0",db.headers()).single().chatId)
                assertEquals("10",db.matches("Token10",db.headers()).single().chatId)
                val usage = TokenUsage(12,4,18,2)
                db.save(turns.last().copy(reply = StreamState(Phase.COMPLETED,"done",usage = usage),sources = listOf("3")))
                assertEquals(usage,db.turns("10").last().reply.usage)
                assertEquals(listOf("3"),db.turns("10").last().sources)
                db.delete("10")
                assertNull(db.active())
                assertTrue(db.turns("10").isEmpty())
                db.select("1")
                db.select(null)
                assertNull(db.active())
                assertEquals(10,db.headers().size)
            }
        } finally { ctx.deleteDatabase(name) }
    }
}
