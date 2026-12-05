package com.gexor.runtime.data.history

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.gexor.runtime.provider.*
import org.json.JSONArray
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

/** All calls are ordered on one worker, including reads after pending stream checkpoints. */
internal class HistoryStore(context: Context, name: String = "chat-history.db") :
    SQLiteOpenHelper(context.applicationContext, name, null, 3, DatabaseErrorHandler { throw SQLiteDatabaseCorruptException("Chat history integrity failure; original files retained") }) {
    companion object {
        val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    }

    init { setWriteAheadLoggingEnabled(true) }
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE chat(id TEXT PRIMARY KEY, title TEXT NOT NULL, named INTEGER NOT NULL, updated INTEGER NOT NULL)")
        db.execSQL("""CREATE TABLE turn(id TEXT PRIMARY KEY, chat_id TEXT NOT NULL REFERENCES chat(id) ON DELETE CASCADE,
            prompt TEXT NOT NULL, model TEXT NOT NULL, epoch TEXT NOT NULL, phase TEXT NOT NULL, reply TEXT NOT NULL,
            detail TEXT, input INTEGER, output INTEGER, total INTEGER, thinking INTEGER, sources TEXT NOT NULL,
            choices TEXT NOT NULL, local INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX turn_chat ON turn(chat_id)")
        db.execSQL("CREATE TABLE workspace(singleton INTEGER PRIMARY KEY CHECK(singleton=1), active TEXT REFERENCES chat(id) ON DELETE SET NULL)")
        db.execSQL("INSERT INTO workspace VALUES(1,NULL)")
        migrateToTwo(db)
        migrateToThree(db)
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion in 1..2 && newVersion == 3)
        if (oldVersion == 1) migrateToTwo(db)
        migrateToThree(db)
    }
    private fun migrateToTwo(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE chat ADD COLUMN created INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE chat SET created=updated")
        db.execSQL("ALTER TABLE chat ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE chat ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE chat ADD COLUMN recall_allowed INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE chat ADD COLUMN draft TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE chat ADD COLUMN reading TEXT")
        db.execSQL("ALTER TABLE workspace ADD COLUMN draft TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE workspace ADD COLUMN recall_enabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE turn ADD COLUMN created INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE turn SET created=(SELECT updated FROM chat WHERE chat.id=turn.chat_id)")
        db.execSQL("ALTER TABLE turn ADD COLUMN source_turns TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("ALTER TABLE turn ADD COLUMN recall_status TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE turn ADD COLUMN context_turns TEXT NOT NULL DEFAULT '[]'")
        db.execSQL("CREATE INDEX chat_activity ON chat(updated DESC)")
        db.execSQL("CREATE INDEX turn_context ON turn(chat_id,epoch,created)")
        db.execSQL("CREATE VIRTUAL TABLE title_search USING fts4(title, tokenize=unicode61)")
        db.execSQL("INSERT INTO title_search(docid,title) SELECT rowid,title FROM chat")
        db.execSQL("CREATE TRIGGER title_search_insert AFTER INSERT ON chat BEGIN INSERT INTO title_search(docid,title) VALUES(new.rowid,new.title); END")
        db.execSQL("CREATE TRIGGER title_search_delete AFTER DELETE ON chat BEGIN DELETE FROM title_search WHERE docid=old.rowid; END")
        db.execSQL("CREATE TRIGGER title_search_update AFTER UPDATE OF title ON chat WHEN old.title<>new.title BEGIN DELETE FROM title_search WHERE docid=old.rowid; INSERT INTO title_search(docid,title) VALUES(new.rowid,new.title); END")
        db.execSQL("CREATE VIRTUAL TABLE turn_search USING fts4(prompt, reply, tokenize=unicode61)")
        db.execSQL("INSERT INTO turn_search(docid,prompt,reply) SELECT rowid,prompt,CASE WHEN phase IN ('SENDING','STREAMING') THEN '' ELSE reply END FROM turn")
        db.execSQL("CREATE TRIGGER turn_search_insert AFTER INSERT ON turn BEGIN INSERT INTO turn_search(docid,prompt,reply) VALUES(new.rowid,new.prompt,CASE WHEN new.phase IN ('SENDING','STREAMING') THEN '' ELSE new.reply END); END")
        db.execSQL("CREATE TRIGGER turn_search_delete AFTER DELETE ON turn BEGIN DELETE FROM turn_search WHERE docid=old.rowid; END")
        // Index complete or interrupted responses, not every streaming checkpoint.
        db.execSQL("""CREATE TRIGGER turn_search_update AFTER UPDATE OF prompt,reply,phase ON turn
            WHEN old.prompt<>new.prompt OR
                (CASE WHEN old.phase IN ('SENDING','STREAMING') THEN '' ELSE old.reply END)<>
                (CASE WHEN new.phase IN ('SENDING','STREAMING') THEN '' ELSE new.reply END)
            BEGIN DELETE FROM turn_search WHERE docid=old.rowid;
            INSERT INTO turn_search(docid,prompt,reply) VALUES(new.rowid,new.prompt,CASE WHEN new.phase IN ('SENDING','STREAMING') THEN '' ELSE new.reply END); END""")
    }
    private fun migrateToThree(db: SQLiteDatabase) {
        // Store only changed search spellings, never rewrite canonical message text.
        db.execSQL("ALTER TABLE chat ADD COLUMN title_key TEXT")
        db.execSQL("ALTER TABLE turn ADD COLUMN prompt_key TEXT")
        db.execSQL("ALTER TABLE turn ADD COLUMN reply_key TEXT")
        for (table in listOf("title_search", "turn_search")) {
            for (event in listOf("insert", "delete", "update")) db.execSQL("DROP TRIGGER ${table}_$event")
        }
        // Backfill in bounded batches; close each cursor before writing.
        fun backfill(table: String, columns: List<String>) {
            var after = Long.MIN_VALUE
            while (true) {
                val rows = db.rawQuery("SELECT rowid," + columns.joinToString(",") +
                    " FROM $table WHERE rowid>? ORDER BY rowid LIMIT 256", arrayOf(after.toString())).use { c ->
                    buildList { while (c.moveToNext()) add(c.getLong(0) to columns.indices.map { indexText(c.getString(it + 1)) }) }
                }
                if (rows.isEmpty()) break
                for ((row, keys) in rows) {
                    if (keys.any { it != null }) {
                        val values = ContentValues().apply { columns.forEachIndexed { i, column -> put("${column}_key", keys[i]) } }
                        db.update(table, values, "rowid=?", arrayOf(row.toString()))
                    }
                }
                after = rows.last().first
            }
        }
        backfill("chat", listOf("title"))
        backfill("turn", listOf("prompt", "reply"))
        rebuildIndexes(db)
        db.execSQL("CREATE TRIGGER title_search_insert AFTER INSERT ON chat BEGIN INSERT INTO title_search(docid,title) VALUES(new.rowid,coalesce(new.title_key,new.title)); END")
        db.execSQL("CREATE TRIGGER title_search_delete AFTER DELETE ON chat BEGIN DELETE FROM title_search WHERE docid=old.rowid; END")
        db.execSQL("CREATE TRIGGER title_search_update AFTER UPDATE OF title,title_key ON chat WHEN old.title<>new.title OR old.title_key IS NOT new.title_key BEGIN DELETE FROM title_search WHERE docid=old.rowid; INSERT INTO title_search(docid,title) VALUES(new.rowid,coalesce(new.title_key,new.title)); END")
        db.execSQL("CREATE TRIGGER turn_search_insert AFTER INSERT ON turn BEGIN INSERT INTO turn_search(docid,prompt,reply) VALUES(new.rowid,coalesce(new.prompt_key,new.prompt),CASE WHEN new.phase IN ('SENDING','STREAMING') THEN '' ELSE coalesce(new.reply_key,new.reply) END); END")
        db.execSQL("CREATE TRIGGER turn_search_delete AFTER DELETE ON turn BEGIN DELETE FROM turn_search WHERE docid=old.rowid; END")
        db.execSQL("""CREATE TRIGGER turn_search_update AFTER UPDATE OF prompt,reply,phase,prompt_key,reply_key ON turn
            WHEN coalesce(old.prompt_key,old.prompt)<>coalesce(new.prompt_key,new.prompt) OR
                (CASE WHEN old.phase IN ('SENDING','STREAMING') THEN '' ELSE coalesce(old.reply_key,old.reply) END)<>
                (CASE WHEN new.phase IN ('SENDING','STREAMING') THEN '' ELSE coalesce(new.reply_key,new.reply) END)
            BEGIN DELETE FROM turn_search WHERE docid=old.rowid;
            INSERT INTO turn_search(docid,prompt,reply) VALUES(new.rowid,coalesce(new.prompt_key,new.prompt),CASE WHEN new.phase IN ('SENDING','STREAMING') THEN '' ELSE coalesce(new.reply_key,new.reply) END); END""")
    }
    private fun rebuildIndexes(db: SQLiteDatabase) {
        db.execSQL("DELETE FROM title_search")
        db.execSQL("INSERT INTO title_search(docid,title) SELECT rowid,coalesce(title_key,title) FROM chat")
        db.execSQL("DELETE FROM turn_search")
        db.execSQL("INSERT INTO turn_search(docid,prompt,reply) SELECT rowid,coalesce(prompt_key,prompt),CASE WHEN phase IN ('SENDING','STREAMING') THEN '' ELSE coalesce(reply_key,reply) END FROM turn")
    }
    fun draft(id: String?): String {
        val sql = if (id == null) "SELECT draft FROM workspace" else "SELECT draft FROM chat WHERE id=?"
        return readableDatabase.rawQuery(sql, id?.let { arrayOf(it) }).use { if (it.moveToFirst()) it.getString(0) else "" }
    }
    fun saveDraft(id: String?, text: String) {
        if (id == null) writableDatabase.execSQL("UPDATE workspace SET draft=?", arrayOf(text))
        else writableDatabase.execSQL("UPDATE chat SET draft=? WHERE id=?", arrayOf(text,id))
    }
    fun reading(id: String?): String? = if (id == null) null else readableDatabase.rawQuery("SELECT reading FROM chat WHERE id=?",arrayOf(id)).use { if (it.moveToFirst()) it.getString(0) else null }
    fun saveReading(id: String, turnId: String?) { writableDatabase.execSQL("UPDATE chat SET reading=? WHERE id=?",arrayOf(turnId,id)) }
    fun recallEnabled(): Boolean = readableDatabase.rawQuery("SELECT recall_enabled FROM workspace",null).use { it.moveToFirst(); it.getInt(0) != 0 }
    fun setRecallEnabled(value: Boolean) { writableDatabase.execSQL("UPDATE workspace SET recall_enabled=?",arrayOf<Any>(if(value) 1 else 0)) }
    fun flags(header: ChatHeader) { writableDatabase.execSQL("UPDATE chat SET pinned=?,archived=?,recall_allowed=? WHERE id=?",arrayOf<Any>(if(header.pinned) 1 else 0,if(header.archived) 1 else 0,if(header.recallAllowed) 1 else 0,header.id)) }
    fun storageBytes(): Long {
        fun size(name: String) = readableDatabase.rawQuery("PRAGMA $name",null).use { it.moveToFirst(); it.getLong(0) }
        val logical=size("page_count") * size("page_size")
        val path=readableDatabase.path
        val file=java.io.File(path)
        return (if(file.exists()) file.length() else logical) + java.io.File(path+"-wal").length() + java.io.File(path+"-shm").length()
    }
    fun active(): String? = readableDatabase.rawQuery("SELECT active FROM workspace", null).use { it.moveToFirst(); it.getString(0) }
    fun select(id: String?) { writableDatabase.execSQL("UPDATE workspace SET active=?", arrayOf(id)) }
    fun headers(): List<ChatHeader> = readableDatabase.rawQuery("SELECT id,title,named,updated,created,pinned,archived,recall_allowed FROM chat ORDER BY updated DESC,rowid DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(ChatHeader(c.getString(0), c.getString(1), c.getInt(2) != 0, c.getLong(3),c.getLong(4),c.getInt(5)!=0,c.getInt(6)!=0,c.getInt(7)!=0)) }
    }
    fun rename(id: String, title: String) { writableDatabase.execSQL("UPDATE chat SET title=?,title_key=?,named=1 WHERE id=?", arrayOf(title,indexText(title),id)) }
    fun delete(id: String) { writableDatabase.delete("chat", "id=?", arrayOf(id)) }

    fun start(header: ChatHeader, turn: ChatTurn, clearDraft: Boolean = true, fromWelcome: Boolean = false) {
        val db = writableDatabase
        db.transaction {
            // REPLACE on the parent would cascade-delete existing messages.
            db.execSQL("INSERT OR IGNORE INTO chat(id,title,named,updated,created,title_key) VALUES(?,?,?,?,?,?)", arrayOf<Any?>(header.id,header.title,if (header.named) 1 else 0,header.updated,header.created,indexText(header.title)))
            db.execSQL("UPDATE chat SET title=?,named=?,updated=?,title_key=? WHERE id=?", arrayOf<Any?>(header.title,if (header.named) 1 else 0,header.updated,indexText(header.title),header.id))
            select(header.id)
            if (clearDraft) saveDraft(header.id, "")
            if (fromWelcome) saveDraft(null, "")
            val values = values(turn).apply { put("id",turn.id); put("chat_id",header.id) }
            if (db.update("turn", values, "id=?", arrayOf(turn.id)) == 0) db.insertOrThrow("turn", null, values)
        }
    }

    fun save(turn: ChatTurn) {
        check(writableDatabase.update("turn", values(turn), "id=?", arrayOf(turn.id)) == 1)
    }
    private fun values(turn: ChatTurn) = ContentValues().apply {
        put("prompt",turn.prompt); put("prompt_key",indexText(turn.prompt)); put("reply_key",indexText(turn.reply.text)); put("model",turn.model); put("epoch",turn.epoch)
        put("phase",turn.reply.phase.name); put("reply",turn.reply.text); put("detail",turn.reply.detail)
        put("input",turn.reply.usage?.input); put("output",turn.reply.usage?.output)
        put("total",turn.reply.usage?.total); put("thinking",turn.reply.usage?.thinking)
        put("sources",JSONArray(turn.sources).toString()); put("choices",JSONArray(turn.choices).toString()); put("local",turn.local)
        put("created",turn.created); put("source_turns",JSONArray(turn.sourceTurns).toString()); put("recall_status",turn.recallStatus); put("context_turns",JSONArray(turn.contextTurns).toString())
    }
    private fun readTurn(c: Cursor): ChatTurn {
        fun string(key: String): String = c.getString(c.getColumnIndexOrThrow(key))
        fun count(key: String) = c.getColumnIndexOrThrow(key).let { if (c.isNull(it)) null else c.getInt(it) }
        fun ids(key: String): List<String> {
            val array = JSONArray(string(key))
            return List(array.length()) { array.getString(it) }
        }
        val stored = Phase.valueOf(string("phase"))
        val phase = if (stored == Phase.STREAMING || stored == Phase.SENDING) Phase.INTERRUPTED else stored
        val usage = TokenUsage(count("input"), count("output"), count("total"), count("thinking"))
            .takeUnless { it == TokenUsage(null,null,null,null) }
        val reply = StreamState(phase, string("reply"), c.getString(c.getColumnIndexOrThrow("detail")), usage)
        return ChatTurn(string("id"), string("prompt"), string("model"), string("epoch"), reply, ids("sources"), ids("choices"), count("local") == 1, c.getLong(c.getColumnIndexOrThrow("created")), ids("source_turns"), string("recall_status"), ids("context_turns"))
    }
    private fun cursor(id: String) = readableDatabase.rawQuery("SELECT * FROM turn WHERE chat_id=? ORDER BY rowid", arrayOf(id))
    fun turns(id: String): List<ChatTurn> = cursor(id).use { c -> buildList { while (c.moveToNext()) add(readTurn(c)) } }
    fun page(id: String, limit: Int = 40, before: String? = null): List<ChatTurn> {
        val sql = if (before == null) "SELECT * FROM turn WHERE chat_id=? ORDER BY rowid DESC LIMIT ?" else "SELECT * FROM turn WHERE chat_id=? AND rowid < (SELECT rowid FROM turn WHERE id=?) ORDER BY rowid DESC LIMIT ?"
        val args = if(before == null) arrayOf(id,limit.toString()) else arrayOf(id,before,limit.toString())
        return readableDatabase.rawQuery(sql,args).use { c -> buildList { while(c.moveToNext()) add(readTurn(c)) }.asReversed() }
    }
    fun pageAt(id: String, turnId: String, limit: Int = 40): List<ChatTurn> = readableDatabase.rawQuery("SELECT * FROM turn WHERE chat_id=? AND rowid <= (SELECT rowid FROM turn WHERE id=?) ORDER BY rowid DESC LIMIT ?",arrayOf(id,turnId,limit.toString())).use { c -> buildList { while(c.moveToNext()) add(readTurn(c)) }.asReversed() }
    fun pageAfter(id: String, turnId: String, limit: Int = 40): List<ChatTurn> = readableDatabase.rawQuery("SELECT * FROM turn WHERE chat_id=? AND rowid > (SELECT rowid FROM turn WHERE id=?) ORDER BY rowid LIMIT ?",arrayOf(id,turnId,limit.toString())).use { c -> buildList { while(c.moveToNext()) add(readTurn(c)) } }
    fun recoverInterrupted() { writableDatabase.execSQL("UPDATE turn SET phase='INTERRUPTED' WHERE phase IN ('SENDING','STREAMING')") }
    fun recover() {
        close()
        val db = writableDatabase
        check(db.rawQuery("PRAGMA quick_check", null).use { it.moveToFirst(); it.getString(0) == "ok" })
        // Derived indexes can be rebuilt from canonical history without dropping messages.
        db.transaction {
            rebuildIndexes(db)
        }
    }
    private fun candidates(terms: Set<String>): Cursor {
        return readableDatabase.rawQuery("SELECT t.* FROM turn t JOIN turn_search ON t.rowid=turn_search.docid WHERE turn_search MATCH ? ORDER BY t.rowid DESC",arrayOf(indexedExpression(terms)))
    }
    fun matches(prompt: String, candidates: List<ChatHeader>): List<Passage> {
        val eligible = candidates.filter { it.recallAllowed && !it.archived }.associateBy { it.id }
        val terms = recallTerms(prompt)
        val ranked = mutableMapOf<String,Passage>()
        val seenChats=mutableSetOf<String>()
        val multi = wantsSeveral(prompt)
        val recent = wantsRecent(prompt)
        val order = if (recent && terms.size<=2 && !multi) compareByDescending<Passage> { it.updated }.thenByDescending { it.score }
            else compareByDescending<Passage> { it.score }.thenByDescending { it.updated }
        // Scan every matching eligible row, but retain only a small ranked candidate pool.
        // The limit is on retained results, not the number of chats searched.
        fun consider(header: ChatHeader, turn: ChatTurn) {
            val p = bestPassage(prompt,header,sequenceOf(turn)) ?: return
            seenChats.add(header.id)
            val key = if (multi) turn.id else header.id
            val old = ranked[key]
            if (old != null) {
                if (order.compare(p,old)<0) ranked[key]=p
            } else if (ranked.size<64) ranked[key]=p
            else {
                val worst=ranked.entries.maxWithOrNull { a,b -> order.compare(a.value,b.value) } ?: return
                if(order.compare(p,worst.value)<0) {
                    ranked.remove(worst.key)
                    ranked[key]=p
                }
            }
        }
        if (terms.isEmpty()) {
            if (!explicitlyRequestsRecentConversation(prompt)) return emptyList()
            return eligible.values.sortedByDescending { it.updated }.take(3).mapNotNull { header ->
                page(header.id, 8).asReversed().firstNotNullOfOrNull { turn -> bestPassage(prompt,header,sequenceOf(turn)) }
            }
        }
        candidates(terms).use { c -> while(c.moveToNext()) {
            eligible[c.getString(c.getColumnIndexOrThrow("chat_id"))]?.let { consider(it,readTurn(c)) }
        } }
        val titleHits = readableDatabase.rawQuery("SELECT c.id FROM chat c JOIN title_search ON c.rowid=title_search.docid WHERE title_search MATCH ?",arrayOf(indexedExpression(terms))).use { c -> buildList { while(c.moveToNext()) add(c.getString(0)) } }
        for (id in titleHits) {
            val header = eligible[id] ?: continue
            if(id !in seenChats) cursor(header.id).use { c -> while(c.moveToNext()) consider(header,readTurn(c)) }
        }
        val ordered = ranked.values.sortedWith(compareByDescending<Passage> { it.score }.thenByDescending { it.updated })
        if (recent && ordered.isNotEmpty() && !multi) {
            val credible = if (terms.size <= 2) ordered else ordered.filter { it.score >= ordered.first().score * 0.65 }
            return credible.sortedWith(compareByDescending<Passage> { it.updated }.thenByDescending { it.score })
        }
        return ordered
    }
    fun context(id: String, epoch: String, current: String, query: String): List<ChatTurn> {
        val recent = readableDatabase.rawQuery("SELECT * FROM turn WHERE chat_id=? AND epoch=? AND id<>? AND local=0 AND reply<>'' AND phase IN ('COMPLETED','CANCELED','INTERRUPTED') ORDER BY rowid DESC LIMIT 12",arrayOf(id,epoch,current)).use { c ->
            buildList { while(c.moveToNext()) add(readTurn(c)) }
        }
        val terms = recallTerms(query)
        if (terms.isEmpty()) return recent.asReversed()
        val h = ChatHeader(id,"",true,0)
        val extra = mutableListOf<Pair<ChatTurn,Int>>()
        readableDatabase.rawQuery("SELECT t.* FROM turn t JOIN turn_search ON t.rowid=turn_search.docid WHERE turn_search MATCH ? AND t.chat_id=? AND t.epoch=? AND t.id<>? AND t.local=0 AND t.reply<>'' AND t.phase IN ('COMPLETED','CANCELED','INTERRUPTED') ORDER BY t.rowid DESC",arrayOf(indexedExpression(terms),id,epoch,current)).use { c ->
            val seen = recent.map { it.id }.toSet()
            while(c.moveToNext()) {
                val t = readTurn(c)
                if (t.id in seen) continue
                val score = bestPassage(query,h.copy(title=""),sequenceOf(t))?.score ?: continue
                extra.add(t to score)
                extra.sortByDescending { it.second }
                if(extra.size > 3) extra.removeAt(extra.lastIndex)
            }
        }
        val ids = (extra.map { it.first.id } + recent.map { it.id }).distinct()
        if (ids.isEmpty()) return emptyList()
        return readableDatabase.rawQuery("SELECT * FROM turn WHERE id IN (" + ids.joinToString(",") { "?" } + ") ORDER BY rowid",ids.toTypedArray()).use { c -> buildList { while(c.moveToNext()) add(readTurn(c)) } }
    }
    fun search(query: String, provider: String? = null, since: Long = 0, offset: Int = 0): List<SearchHit> {
        val terms = normalizedTerms(query).take(24).toSet()
        if (terms.isEmpty()) return emptyList()
        // Android's FTS4 parser does not consistently recognize explicit AND.
        // Aliases are canonicalized when indexed; intersect independent prefix
        // hits in SQL to require every distinct term on the same indexed row.
        // At most 24 lookups per table, with no extra alias lookups.
        val expressions = terms.map { "\"$it*\"" }
        fun hits(table: String) = expressions.joinToString(" INTERSECT ") {
            "SELECT docid FROM $table WHERE $table MATCH ?"
        }
        val contentHits = hits("turn_search")
        val titleHits = hits("title_search")
        val filter = if (provider == null) "" else " AND t.model=?"
        val titleFilter = if (provider == null) "" else " AND x.model=?"
        val sql = """WITH content_hits AS ($contentHits), title_hits AS ($titleHits)
            SELECT t.*,c.title AS chat_title FROM turn t JOIN chat c ON c.id=t.chat_id
            WHERE t.rowid IN (
                SELECT docid FROM content_hits
                UNION
                SELECT MAX(x.rowid) FROM turn x
                    WHERE x.chat_id IN (
                        SELECT h.id FROM chat h WHERE h.rowid IN (
                            SELECT docid FROM title_hits
                        )
                    ) AND x.created>=?$titleFilter GROUP BY x.chat_id
            ) AND t.created>=?$filter ORDER BY t.rowid DESC LIMIT 60 OFFSET ?"""
        val args = buildList {
            addAll(expressions); addAll(expressions); add(since.toString()); if(provider!=null)add(provider)
            add(since.toString()); if(provider!=null)add(provider); add(offset.toString())
        }.toTypedArray()
        return readableDatabase.rawQuery(sql,args).use { c -> buildList {
            while(c.moveToNext()) {
                val t = readTurn(c)
                val content = t.prompt + "\n" + t.reply.text
                add(SearchHit(c.getString(c.getColumnIndexOrThrow("chat_id")),t.id,c.getString(c.getColumnIndexOrThrow("chat_title")),searchExcerpt(content,terms),t.created))
            }
        } }
    }
}
