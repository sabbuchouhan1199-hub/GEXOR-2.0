package com.gexor.runtime.data.history

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import com.gexor.runtime.provider.*
import org.json.JSONArray
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

/** All calls are ordered on one worker, including reads after pending stream checkpoints. */
internal class HistoryStore(context: Context, name: String = "chat-history.db") :
    SQLiteOpenHelper(context.applicationContext, name, null, 2) {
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
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion == 1 && newVersion == 2)
        migrateToTwo(db)
    }
    private fun migrateToTwo(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE chat ADD COLUMN created INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE chat SET created=updated")
        db.execSQL("ALTER TABLE chat ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE chat ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE chat ADD COLUMN recall_allowed INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE chat ADD COLUMN draft TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE chat ADD COLUMN reading INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE workspace ADD COLUMN draft TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE workspace ADD COLUMN recall_enabled INTEGER NOT NULL DEFAULT 1")
        db.execSQL("CREATE INDEX chat_activity ON chat(updated DESC)")
        db.execSQL("CREATE VIRTUAL TABLE turn_search USING fts4(prompt, reply, tokenize=unicode61)")
        db.execSQL("INSERT INTO turn_search(docid,prompt,reply) SELECT rowid,prompt,reply FROM turn")
        db.execSQL("CREATE TRIGGER turn_search_insert AFTER INSERT ON turn BEGIN INSERT INTO turn_search(docid,prompt,reply) VALUES(new.rowid,new.prompt,new.reply); END")
        db.execSQL("CREATE TRIGGER turn_search_delete AFTER DELETE ON turn BEGIN DELETE FROM turn_search WHERE docid=old.rowid; END")
        db.execSQL("CREATE TRIGGER turn_search_update AFTER UPDATE OF prompt,reply ON turn WHEN old.prompt<>new.prompt OR old.reply<>new.reply BEGIN DELETE FROM turn_search WHERE docid=old.rowid; INSERT INTO turn_search(docid,prompt,reply) VALUES(new.rowid,new.prompt,new.reply); END")
    }
    fun draft(id: String?): String {
        val sql = if (id == null) "SELECT draft FROM workspace" else "SELECT draft FROM chat WHERE id=?"
        return readableDatabase.rawQuery(sql, id?.let { arrayOf(it) }).use { if (it.moveToFirst()) it.getString(0) else "" }
    }
    fun saveDraft(id: String?, text: String) {
        if (id == null) writableDatabase.execSQL("UPDATE workspace SET draft=?", arrayOf(text))
        else writableDatabase.execSQL("UPDATE chat SET draft=? WHERE id=?", arrayOf(text,id))
    }
    fun reading(id: String?): Int = if (id == null) 0 else readableDatabase.rawQuery("SELECT reading FROM chat WHERE id=?",arrayOf(id)).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    fun saveReading(id: String, index: Int) { writableDatabase.execSQL("UPDATE chat SET reading=? WHERE id=?",arrayOf<Any>(index,id)) }
    fun recallEnabled(): Boolean = readableDatabase.rawQuery("SELECT recall_enabled FROM workspace",null).use { it.moveToFirst(); it.getInt(0) != 0 }
    fun setRecallEnabled(value: Boolean) { writableDatabase.execSQL("UPDATE workspace SET recall_enabled=?",arrayOf<Any>(if(value) 1 else 0)) }
    fun flags(header: ChatHeader) { writableDatabase.execSQL("UPDATE chat SET pinned=?,archived=?,recall_allowed=? WHERE id=?",arrayOf<Any>(if(header.pinned) 1 else 0,if(header.archived) 1 else 0,if(header.recallAllowed) 1 else 0,header.id)) }
    fun storageBytes(): Long {
        fun size(name: String) = readableDatabase.rawQuery("PRAGMA $name",null).use { it.moveToFirst(); it.getLong(0) }
        return size("page_count") * size("page_size")
    }
    fun active(): String? = readableDatabase.rawQuery("SELECT active FROM workspace", null).use { it.moveToFirst(); it.getString(0) }
    fun select(id: String?) { writableDatabase.execSQL("UPDATE workspace SET active=?", arrayOf(id)) }
    fun headers(): List<ChatHeader> = readableDatabase.rawQuery("SELECT id,title,named,updated,created,pinned,archived,recall_allowed FROM chat ORDER BY updated DESC,rowid DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(ChatHeader(c.getString(0), c.getString(1), c.getInt(2) != 0, c.getLong(3),c.getLong(4),c.getInt(5)!=0,c.getInt(6)!=0,c.getInt(7)!=0)) }
    }
    fun rename(id: String, title: String) { writableDatabase.execSQL("UPDATE chat SET title=?,named=1 WHERE id=?", arrayOf(title,id)) }
    fun delete(id: String) { writableDatabase.delete("chat", "id=?", arrayOf(id)) }

    fun start(header: ChatHeader, turn: ChatTurn) {
        val db = writableDatabase
        db.transaction {
            // REPLACE on the parent would cascade-delete existing messages.
            db.execSQL("INSERT OR IGNORE INTO chat(id,title,named,updated,created) VALUES(?,?,?,?,?)", arrayOf<Any>(header.id,header.title,if (header.named) 1 else 0,header.updated,header.created))
            db.execSQL("UPDATE chat SET title=?,named=?,updated=? WHERE id=?", arrayOf<Any>(header.title,if (header.named) 1 else 0,header.updated,header.id))
            select(header.id)
            saveDraft(header.id, "")
            saveDraft(null, "")
            val values = values(turn).apply { put("id",turn.id); put("chat_id",header.id) }
            if (db.update("turn", values, "id=?", arrayOf(turn.id)) == 0) db.insertOrThrow("turn", null, values)
        }
    }

    fun save(turn: ChatTurn) {
        check(writableDatabase.update("turn", values(turn), "id=?", arrayOf(turn.id)) == 1)
    }
    private fun values(turn: ChatTurn) = ContentValues().apply {
        put("prompt",turn.prompt); put("model",turn.model); put("epoch",turn.epoch)
        put("phase",turn.reply.phase.name); put("reply",turn.reply.text); put("detail",turn.reply.detail)
        put("input",turn.reply.usage?.input); put("output",turn.reply.usage?.output)
        put("total",turn.reply.usage?.total); put("thinking",turn.reply.usage?.thinking)
        put("sources",JSONArray(turn.sources).toString()); put("choices",JSONArray(turn.choices).toString()); put("local",turn.local)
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
        return ChatTurn(string("id"), string("prompt"), string("model"), string("epoch"), reply, ids("sources"), ids("choices"), count("local") == 1)
    }
    private fun cursor(id: String) = readableDatabase.rawQuery("SELECT * FROM turn WHERE chat_id=? ORDER BY rowid", arrayOf(id))
    fun turns(id: String): List<ChatTurn> = cursor(id).use { c -> buildList { while (c.moveToNext()) add(readTurn(c)) } }
    fun page(id: String, limit: Int = 40, before: String? = null): List<ChatTurn> {
        val sql = if (before == null) "SELECT * FROM turn WHERE chat_id=? ORDER BY rowid DESC LIMIT ?" else "SELECT * FROM turn WHERE chat_id=? AND rowid < (SELECT rowid FROM turn WHERE id=?) ORDER BY rowid DESC LIMIT ?"
        val args = if(before == null) arrayOf(id,limit.toString()) else arrayOf(id,before,limit.toString())
        return readableDatabase.rawQuery(sql,args).use { c -> buildList { while(c.moveToNext()) add(readTurn(c)) }.asReversed() }
    }
    private fun candidates(terms: Set<String>): Cursor {
        return readableDatabase.rawQuery("SELECT t.* FROM turn t JOIN turn_search s ON t.rowid=s.docid WHERE turn_search MATCH ? ORDER BY t.rowid DESC",arrayOf(searchExpression(terms)))
    }
    fun matches(prompt: String, candidates: List<ChatHeader>): List<Passage> {
        val eligible = candidates.filter { it.recallAllowed && !it.archived }.associateBy { it.id }
        val terms = recallTerms(prompt)
        val ranked = mutableMapOf<String,Passage>()
        fun consider(header: ChatHeader, turn: ChatTurn) {
            val p = bestPassage(prompt,header,sequenceOf(turn)) ?: return
            if (p.score > (ranked[header.id]?.score ?: -1)) ranked[header.id] = p
        }
        if (terms.isEmpty()) return emptyList()
        candidates(terms).use { c -> while(c.moveToNext()) {
            eligible[c.getString(c.getColumnIndexOrThrow("chat_id"))]?.let { consider(it,readTurn(c)) }
        } }
        for (header in eligible.values) if (tokens(header.title).any { it in terms } && header.id !in ranked) {
            page(header.id, 8).forEach { consider(header,it) }
        }
        return ranked.values.sortedWith(compareByDescending<Passage> { it.score }.thenByDescending { it.updated })
    }
    fun search(query: String, provider: String? = null, since: Long = 0): List<SearchHit> {
        val terms = tokens(query).take(24).toSet()
        if (terms.isEmpty()) return emptyList()
        val heads = headers().associateBy { it.id }
        val out = mutableListOf<SearchHit>()
        candidates(terms).use { c -> while(c.moveToNext() && out.size < 100) {
            val h = heads[c.getString(c.getColumnIndexOrThrow("chat_id"))] ?: continue
            val t = readTurn(c)
            if(h.updated < since || (provider != null && t.model != provider)) continue
            val content = t.prompt + "\n" + t.reply.text
            val offset = terms.map { content.indexOf(it,ignoreCase=true) }.filter { it >= 0 }.minOrNull() ?: 0
            val start = (offset - 40).coerceAtLeast(0)
            out.add(SearchHit(h.id,t.id,h.title,content.drop(start).take(200),h.updated))
        } }
        for (h in heads.values) if (out.size < 100 && h.updated >= since && tokens(h.title).any { it in terms } && out.none { it.chatId == h.id }) {
            val t = page(h.id,1).lastOrNull() ?: continue
            if(provider == null || t.model == provider) out.add(SearchHit(h.id,t.id,h.title,t.prompt.take(200),h.updated))
        }
        return out
    }
}
