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

    @Test fun emptyRecallOnlyFallsBackForExplicitConversationRequests() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "recall-policy-" + UUID.randomUUID() + ".db"
        try {
            HistoryStore(ctx, name).use { db ->
                db.start(ChatHeader("old","Garden notes",true,1),
                    ChatTurn("t1","Water flowers","fixture","epoch",StreamState(Phase.COMPLETED,"Daily")))
                db.start(ChatHeader("new","Dinner notes",true,2),
                    ChatTurn("t2","Cook rice","fixture","epoch",StreamState(Phase.COMPLETED,"Ready")))
                assertTrue(db.matches("Mere app ka last status kya tha?",db.headers()).isEmpty())
                for (prompt in listOf("last chat","pichli baat","recent conversation")) {
                    assertEquals("new",db.matches(prompt,db.headers()).first().chatId)
                }
            }
        } finally { ctx.deleteDatabase(name) }
    }

    @Test fun searchReturnsNormalizedEmojiSafePreviewWithoutRewritingStoredText() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "unicode-search-" + UUID.randomUUID() + ".db"
        val original = "x".repeat(70) + "🚀" + "a".repeat(39) + "ＢＵＩＬＤ status"
        try {
            HistoryStore(ctx, name).use { db ->
                // ASCII title supplies the FTS4 hit; the preview must find the
                // compatibility spelling inside the original message.
                db.start(ChatHeader("chat","Build",true,1),
                    ChatTurn("turn",original,"fixture","epoch",StreamState(Phase.COMPLETED,"Done")))
                val raw = db.readableDatabase
                fun indexedTitle(expression: String) = raw.rawQuery(
                    "SELECT docid FROM title_search WHERE title_search MATCH ?", arrayOf(expression)
                ).use { it.count }
                assertEquals("Single canonical prefix must match title",1,indexedTitle("\"build*\""))
                val combined = indexedTitle(searchExpression(setOf("build"),prefix=true))
                println("FTS alias regression: canonical prefix=1, legacy combined expression=$combined")
                val hits = db.search("build")
                assertEquals("Title-only FTS lookup must find the saved turn",1,hits.size)
                val hit = hits.single()
                assertTrue(hit.excerpt.startsWith("🚀"))
                assertTrue(hit.excerpt.contains("BUILD status"))
                assertEquals(original,db.turns("chat").single().prompt)
                assertEquals(listOf("turn"),db.search("build",provider="fixture").map { it.turnId })
                assertTrue(db.search("build",provider="other").isEmpty())
            }
        } finally { ctx.deleteDatabase(name) }
    }


    @Test fun conjunctiveAliasesCompatibilityAndOlderTitleRecall() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "search-v3-" + UUID.randomUUID() + ".db"
        try {
            HistoryStore(ctx,name).use { db ->
                fun add(id: String, title: String, prompt: String, reply: String) {
                    db.start(ChatHeader(id,title,true,1),ChatTurn(id+"-t",prompt,"fixture","epoch",StreamState(Phase.COMPLETED,reply)))
                }
                add("both","Notes","बिल्ड एपीके","oﬃce ＡＢＣ")
                add("one","Other","build","unrelated")
                add("other","Unrelated","apk","nothing relevant")
                add("split","Notes","build","apk")
                val split = db.headers().first { it.id == "split" }
                db.start(split, ChatTurn("split-other","different","fixture","epoch",StreamState(Phase.COMPLETED,"other")))
                add("title","Build APK","plain","plain")
                assertEquals(setOf("both","split","title"),db.search("build apk").map { it.chatId }.toSet())
                assertEquals(setOf("both","split","title"),db.search("बिल्ड apk").map { it.chatId }.toSet())
                assertEquals("both",db.search("office abc").single().chatId)
                assertEquals("oﬃce ＡＢＣ",db.turns("both").single().reply.text)
                add("prompt","Other notes","ｏｆｆｉｃｅ","done")
                assertEquals(setOf("both","prompt"),db.search("office").map { it.chatId }.toSet())
                add("long","Old title","Original question", "Useful historical evidence about the original implementation and its decisions. ".repeat(10))
                val h = db.headers().first { it.id == "long" }
                repeat(12) { db.start(h, ChatTurn("short-$it","followup","fixture","epoch",StreamState(Phase.COMPLETED,"ok"))) }
                db.rename("long","Keystore")
                assertEquals("long-t", db.matches("keystore migration regression",db.headers()).single().turnId)
                add("status","Notes","app status","Passing")
                assertEquals("status",db.matches("Mere app ka last status kya tha?",db.headers()).single().chatId)
                db.recover()
                assertEquals(setOf("both","prompt"),db.search("office").map { it.chatId }.toSet())
            }
        } finally { ctx.deleteDatabase(name) }
    }

    @Test fun titleSearchChoosesLatestEligibleTurnAndDeduplicatesContentMatches() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "title-search-" + UUID.randomUUID() + ".db"
        try {
            HistoryStore(ctx,name).use { db ->
                val header = ChatHeader("chat","Build notes",true,1)
                db.start(header,ChatTurn("older","Earlier", "gemini","epoch",StreamState(Phase.COMPLETED,"Answer"),created=10))
                db.start(header,ChatTurn("newer","Build result","offline","epoch",StreamState(Phase.COMPLETED,"Done"),created=20))
                assertEquals(listOf("newer"),db.search("build").map { it.turnId })
                assertEquals(listOf("newer"),db.search("बिल्ड").map { it.turnId })
                assertEquals(listOf("older"),db.search("build",provider="gemini").map { it.turnId })
                assertTrue(db.search("build",provider="gemini",since=11).isEmpty())
                assertEquals(listOf("newer"),db.search("build",since=15).map { it.turnId })
                db.rename("chat","Release notes")
                assertEquals(listOf("newer"),db.search("build").map { it.turnId })
                assertEquals(listOf("newer"),db.search("release").map { it.turnId })
                db.start(ChatHeader("hindi","अलग विषय",true,2),
                    ChatTurn("hindi-turn","बिल्ड सफल", "gemini","epoch",StreamState(Phase.COMPLETED,"तैयार"),created=30))
                assertEquals(listOf("hindi-turn","newer"),db.search("build").map { it.turnId })
                assertEquals(listOf("hindi-turn","newer"),db.search("बिल्ड").map { it.turnId })
            }
        } finally { ctx.deleteDatabase(name) }
    }
}
