package com.gexor.runtime

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class EventQueue(private val dir: File, private val maxBytes: Long = 4L * 1024 * 1024) {
    private val active get() = File(dir, "active.log")

    @Synchronized fun append(line: String): Boolean {
        dir.mkdirs()
        val bytes = line.toByteArray(Charsets.UTF_8)
        val used = dir.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }
        if (bytes.size.toLong() > maxBytes - used) return false // Preserve unsent and in-flight files.
        active.appendBytes(bytes)
        if (active.length() >= 32768) seal()
        return true
    }

    @Synchronized fun clearPending() {
        dir.listFiles().orEmpty().filter { it == active || it.extension == "txt" }.forEach { check(it.delete()) }
    }

    private fun seal() {
        if (active.length() > 0) {
            val name = System.currentTimeMillis().toString() + "-" + UUID.randomUUID() + ".txt"
            check(active.renameTo(File(dir, name)))
        }
    }

    @Synchronized fun pending(): List<File> {
        seal()
        return dir.listFiles().orEmpty().filter { it.extension == "txt" }.sortedBy { it.name }
    }

    fun drain(send: (String, ByteArray) -> Unit) {
        for (file in pending()) {
            send(file.name, file.readBytes())
            check(file.delete())
        }
    }
}

/** Event codes only: never enqueue credentials, user text or provider responses. */
object Diagnostics {
    private val writer = Executors.newSingleThreadExecutor()
    @Volatile private var app: Application? = null
    private var events: EventQueue? = null
    @Synchronized internal fun queue(context: Context): EventQueue = events ?: EventQueue(File(context.noBackupFilesDir, "event-queue")).also { events = it }

    @Synchronized fun initialize(context: Context) {
        if (app != null) return
        queue(context)
        app = context.applicationContext as Application
        event("process_start_android_" + Build.VERSION.SDK_INT)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous != null) Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                event("uncaught_" + error.javaClass.simpleName)
                error.stackTrace.firstOrNull { it.className.startsWith("com.gexor.runtime.") }?.let {
                    event("frame_" + it.className + "." + it.methodName + "_" + it.lineNumber)
                }
                writer.submit {}.get(500, TimeUnit.MILLISECONDS)
            } catch (_: Exception) { /* Crash logging is best effort. */ }
            finally { previous.uncaughtException(thread, error) }
        }
    }

    internal fun event(code: String) {
        val context = app ?: return
        val line = Instant.now().toString() + " " + code + "\n"
        writer.execute {
            try {
                if (!queue(context).append(line)) {
                    android.util.Log.w("GEXOR", "Local report queue full; new event omitted")
                }
                ReportSync.schedule(context)
            } catch (error: Exception) {
                android.util.Log.w("GEXOR", "Device event could not be queued: " + error.javaClass.simpleName)
            }
        }
    }
}
