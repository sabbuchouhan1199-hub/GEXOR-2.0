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
    private fun active(build: Long?) = File(dir, if (build == null) "active.log" else "build-$build.log")
    private fun activeFiles() = dir.listFiles().orEmpty().filter { it.isFile && (it.name == "active.log" || it.name.matches(Regex("build-[1-9][0-9]*\\.log"))) }

    @Synchronized fun append(line: String, build: Long? = null): Boolean {
        require(build == null || build > 0)
        dir.mkdirs()
        val active = active(build)
        val bytes = line.toByteArray(Charsets.UTF_8)
        val used = dir.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }
        if (bytes.size.toLong() > maxBytes - used) return false // Preserve unsent and in-flight files.
        active.appendBytes(bytes)
        if (active.length() >= 32768) seal(active)
        return true
    }

    @Synchronized fun clearPending() {
        (activeFiles() + dir.listFiles().orEmpty().filter { it.isFile && it.extension == "txt" }).forEach { check(it.delete()) }
    }

    private fun seal(active: File) {
        if (active.length() > 0) {
            val prefix = if (active.name == "active.log") "" else active.nameWithoutExtension + "-"
            val name = prefix + System.currentTimeMillis().toString() + "-" + UUID.randomUUID() + ".txt"
            check(active.renameTo(File(dir, name)))
        }
    }

    @Synchronized fun pending(): List<File> {
        activeFiles().forEach(::seal)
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
    private data class Runtime(val app: Application, val build: Long, val version: String)
    @Volatile private var runtime: Runtime? = null
    private var events: EventQueue? = null
    @Synchronized internal fun queue(context: Context): EventQueue = events ?: EventQueue(File(context.noBackupFilesDir, "event-queue")).also { events = it }

    @Suppress("DEPRECATION")
    @Synchronized fun initialize(context: Context) {
        if (runtime != null) return
        queue(context)
        val app = context.applicationContext as Application
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        val build = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        runtime = Runtime(app, build, (info.versionName ?: "unknown").replace(Regex("[^A-Za-z0-9._-]"), "_"))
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
        val current = runtime ?: return
        val context = current.app
        // Capture the installed APK identity at event creation, not at upload or release publication.
        val line = Instant.now().toString() + " build=" + current.build + " version=" + current.version + " " + code + "\n"
        writer.execute {
            try {
                if (!queue(context).append(line, current.build)) {
                    android.util.Log.w("GEXOR", "Local report queue full; new event omitted")
                }
                ReportSync.schedule(context)
            } catch (error: Exception) {
                android.util.Log.w("GEXOR", "Device event could not be queued: " + error.javaClass.simpleName)
            }
        }
    }
}
