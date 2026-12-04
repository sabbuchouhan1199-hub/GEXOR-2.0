package com.gexor.runtime

import android.content.Context
import android.os.Build
import java.io.File
import java.io.OutputStream
import java.time.Instant

/** Callers supply fixed event codes only. Never pass user or provider text. */
object Diagnostics {
    private var journal: File? = null
    private var app: Context? = null

    @Synchronized fun initialize(context: Context) {
        if (journal != null) return
        app = context.applicationContext
        journal = File(context.noBackupFilesDir, "p4-events.txt")
        event("process_start_android_" + Build.VERSION.SDK_INT)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous != null) Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                event("uncaught_" + error.javaClass.simpleName)
                error.stackTrace.firstOrNull { it.className.startsWith("com.gexor.runtime.") }?.let {
                    event("frame_" + it.className + "." + it.methodName + "_" + it.lineNumber)
                }
            } finally {
                previous.uncaughtException(thread, error)
            }
        }
    }

    @Synchronized internal fun event(code: String) {
        try {
            journal?.appendText(Instant.now().toString() + " " + code + "\n")
            app?.let { ReportSync.schedule(it) }
        } catch (_: java.io.IOException) {
            // A full filesystem should not prevent offline chat.
        }
    }

    @Synchronized fun shortReport(): String? {
        val file = checkNotNull(journal)
        if (file.length() > 3000) return null
        return file.readText()
    }

    @Synchronized fun export(output: OutputStream) {
        checkNotNull(journal).inputStream().use { it.copyTo(output) }
    }
}
