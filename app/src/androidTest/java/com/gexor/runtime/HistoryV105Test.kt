package com.gexor.runtime

import android.content.Context
import android.os.SystemClock
import androidx.core.database.sqlite.transaction
import androidx.test.platform.app.InstrumentationRegistry
import com.gexor.runtime.data.history.*
import com.gexor.runtime.provider.*
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class HistoryV105Test {
    @Test fun migratesV1WithoutLosingVisibleTextUsageOrSelection() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val name="history-v1-"+UUID.randomUUID()+".db"
        try {
            ctx.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use { db ->
                db.execSQL("CREATE TABLE chat(id TEXT PRIMARY KEY, title TEXT NOT NULL, named INTEGER NOT NULL, updated INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE turn(id TEXT PRIMARY KEY, chat_id TEXT NOT NULL REFERENCES chat(id) ON DELETE CASCADE, prompt TEXT NOT NULL, model TEXT NOT NULL, epoch TEXT NOT NULL, phase TEXT NOT NULL, reply TEXT NOT NULL, detail TEXT, input INTEGER, output INTEGER, total INTEGER, thinking INTEGER, sources TEXT NOT NULL, choices TEXT NOT NULL, local INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX turn_chat ON turn(chat_id)")
                db.execSQL("CREATE TABLE workspace(singleton INTEGER PRIMARY KEY CHECK(singleton=1), active TEXT REFERENCES chat(id) ON DELETE SET NULL)")
                db.execSQL("INSERT INTO chat VALUES('old','Legacy title',1,100)")
                db.execSQL("INSERT INTO workspace VALUES(1,'old')")
                db.execSQL("INSERT INTO turn VALUES('t','old','Migration marker','fixture','epoch','STREAMING','visible prefix oﬃce',NULL,12,3,15,NULL,'[]','[]',0)")
                db.version=1
            }
            HistoryStore(ctx,name).use { db ->
                assertEquals("old",db.active())
                db.recoverInterrupted()
                val turn=db.turns("old").single()
                assertEquals(Phase.INTERRUPTED,turn.reply.phase)
                assertEquals("visible prefix oﬃce",turn.reply.text)
                assertEquals("t",db.search("office").single().turnId)
                assertEquals(15,turn.reply.usage?.total)
                assertEquals("t",db.search("visible prefix").single().turnId)
                assertEquals(100L,db.headers().single().created)
                db.saveDraft("old","draft")
                db.saveReading("old","t")
                db.flags(db.headers().single().copy(pinned=true,recallAllowed=false))
                db.setRecallEnabled(false)
            }
            HistoryStore(ctx,name).use { db ->
                assertEquals("draft",db.draft("old"))
                assertEquals("t",db.reading("old"))
                assertTrue(db.headers().single().pinned)
                assertFalse(db.recallEnabled())
                assertTrue(db.matches("Migration marker",db.headers()).isEmpty())
                assertEquals("old",db.search("Legacy title").single().chatId)
                db.recover()
                assertEquals("t",db.search("visible").single().turnId)
                db.delete("old")
                assertTrue(db.search("visible").isEmpty())
                assertNull(db.active())
            }
        } finally { ctx.deleteDatabase(name) }
    }

    @Test fun indexedHistorySearchSpansTenThousandChatsAndHundredThousandTurns() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val name="history-large-"+UUID.randomUUID()+".db"
        try {
            HistoryStore(ctx,name).use { db ->
                val raw=db.writableDatabase
                val started=SystemClock.elapsedRealtime()
                raw.transaction {
                    compileStatement("INSERT INTO chat(id,title,named,updated,created) VALUES(?,?,1,?,?)").use { chat ->
                        compileStatement("INSERT INTO turn(id,chat_id,prompt,model,epoch,phase,reply,sources,choices,local,created) VALUES(?,?,?,'fixture','epoch','COMPLETED',?,'[]','[]',0,?)").use { turn ->
                            for(i in 0 until 10000) {
                                val id="c"+i
                                chat.bindString(1,id);chat.bindString(2,if(i==0) "Ancient title" else "Topic "+i)
                                chat.bindLong(3,i.toLong());chat.bindLong(4,i.toLong());chat.executeInsert()
                                for(j in 0 until 10) {
                                    val n=i*10+j
                                    turn.bindString(1,"t"+n);turn.bindString(2,id)
                                    turn.bindString(3,"buildneedle"+n);turn.bindString(4,"answer "+n)
                                    turn.bindLong(5,n.toLong());turn.executeInsert()
                                }
                            }
                        }
                    }
                }
                val headers=db.headers()
                assertEquals(10000,headers.size)
                val before=SystemClock.elapsedRealtime()
                assertEquals("c0",db.matches("buildneedle0",headers).single().chatId)
                val recallMs=SystemClock.elapsedRealtime()-before
                val searchStart=SystemClock.elapsedRealtime()
                assertEquals("t0",db.search("buildneedle0").last().turnId)
                val searchMs=SystemClock.elapsedRealtime()-searchStart
                assertEquals(60,db.search("buildneedle").size)
                assertEquals(60,db.search("buildneedle",offset=60).size)
                assertEquals("c0",db.search("Ancient title").single().chatId)
                assertEquals("t4",db.pageAt("c0","t4").last().id)
                assertEquals("t5",db.pageAfter("c0","t4").first().id)
                db.flags(headers.last().copy(archived=true))
                assertTrue(db.matches("buildneedle0",db.headers()).isEmpty())
                assertTrue(db.search("buildneedle0").any { it.turnId=="t0" })
                println("History synthetic fixture: 10000 chats / 100000 turns, seed "+(before-started)+"ms, selective recall "+recallMs+"ms, selective search "+searchMs+"ms")
            }
        } finally { ctx.deleteDatabase(name) }
    }
}
