package com.gexor.runtime.data.history

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.gexor.runtime.provider.*
import org.json.JSONArray
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

/** All calls are ordered on one worker, including reads after pending stream checkpoints. */
internal class HistoryStore(context: Context, name: String = "chat-history.db") :
    SQLiteOpenHelper(context.applicationContext, name, null, 1) {
    companion object {
        val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    }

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
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Unsupported history schema upgrade from $oldVersion to $newVersion")
    }
    fun active(): String? = readableDatabase.rawQuery("SELECT active FROM workspace", null).use { it.moveToFirst(); it.getString(0) }
    fun select(id: String?) { writableDatabase.execSQL("UPDATE workspace SET active=?", arrayOf(id)) }
    fun headers(): List<ChatHeader> = readableDatabase.rawQuery("SELECT id,title,named,updated FROM chat ORDER BY updated DESC,rowid DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(ChatHeader(c.getString(0), c.getString(1), c.getInt(2) != 0, c.getLong(3))) }
    }
    fun rename(id: String, title: String) { writableDatabase.execSQL("UPDATE chat SET title=?,named=1 WHERE id=?", arrayOf(title,id)) }
    fun delete(id: String) { writableDatabase.delete("chat", "id=?", arrayOf(id)) }

    fun start(header: ChatHeader, turn: ChatTurn) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // REPLACE on the parent would cascade-delete existing messages.
            db.execSQL("INSERT OR IGNORE INTO chat VALUES(?,?,?,?)", arrayOf<Any>(header.id,header.title,if (header.named) 1 else 0,header.updated))
            db.execSQL("UPDATE chat SET title=?,named=?,updated=? WHERE id=?", arrayOf<Any>(header.title,if (header.named) 1 else 0,header.updated,header.id))
            select(header.id)
            val values = values(turn).apply { put("id",turn.id); put("chat_id",header.id) }
            if (db.update("turn", values, "id=?", arrayOf(turn.id)) == 0) db.insertOrThrow("turn", null, values)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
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
    fun matches(prompt: String, candidates: List<ChatHeader>): List<Passage> = candidates.take(RECALL_LIMIT).mapNotNull { header ->
        cursor(header.id).use { c ->
            bestPassage(prompt, header, sequence { while (c.moveToNext()) yield(readTurn(c)) })
        }
    }.sortedByDescending { it.score }
}
