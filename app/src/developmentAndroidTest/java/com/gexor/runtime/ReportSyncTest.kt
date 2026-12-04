package com.gexor.runtime

import android.app.job.JobScheduler
import android.content.Context
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import com.gexor.runtime.data.credentials.CredentialStore
import com.gexor.runtime.updates.cacheIsFresh
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import org.junit.Test
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ReportSyncTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = ReportSync.prefs(ctx)
    private val dir = File(ctx.noBackupFilesDir, "event-queue")
    private val legacy = File(ctx.noBackupFilesDir, "p4-events.txt")

    @Before fun setup() {
        prefs.edit().clear().commit()
        dir.deleteRecursively()
        legacy.delete()
        ReportSync.connect(ctx, "device-test-only") {} // Tests drive upload attempts with an isolated transport.
    }
    @After fun cleanup() {
        ReportSync.disconnect(ctx)
        legacy.delete()
        dir.deleteRecursively()
        prefs.edit().clear().commit()
    }
    @Test fun offlineThenRetryAfterLostAcknowledgement() = runBlocking {
        val queue = Diagnostics.queue(ctx)
        queue.append("one\n")
        queue.append("two\n")
        val remote = mutableMapOf<String, String>()
        assertTrue(ReportSync.upload(ctx) { _, _, _, _ -> throw IOException("offline") })
        assertTrue(ReportSync.upload(ctx) { _, path, _, body ->
            if (path.isEmpty()) JSONObject().put("private", true) else {
                remote[path] = body!!.getString("content")
                throw IOException("ack lost")
            }
        })
        assertEquals(1, EventQueue(dir).pending().size)
        assertFalse(ReportSync.upload(ctx) { _, path, _, body ->
            when {
                path.isEmpty() -> JSONObject().put("private", true)
                body != null -> throw ReportSync.HttpFailure(422)
                else -> JSONObject().put("content", remote.getValue(path))
            }
        })
        assertEquals("one\ntwo\n", String(Base64.decode(remote.values.single(), Base64.DEFAULT)))
        assertTrue(EventQueue(dir).pending().isEmpty())
    }

    @Test fun pendingBuildsStaySeparateAcrossUpgradeAndRetry() = runBlocking {
        val queue = Diagnostics.queue(ctx)
        queue.append("legacy\n")
        queue.append("build=121 version=1.1.0 old\n", 121)
        queue.append("build=122 version=1.1.0 new\n", 122)
        val remote = mutableMapOf<String, String>()
        assertTrue(ReportSync.upload(ctx) { _, path, _, body ->
            if (path.isEmpty()) JSONObject().put("private", true) else {
                remote[path] = body!!.getString("content")
                throw IOException("ack lost")
            }
        })
        val first = remote.keys.single()
        assertFalse(ReportSync.upload(ctx) { _, path, _, body ->
            when {
                path.isEmpty() -> JSONObject().put("private", true)
                body == null -> JSONObject().put("content", remote.getValue(path))
                remote.containsKey(path) -> throw ReportSync.HttpFailure(422)
                else -> { remote[path] = body.getString("content"); JSONObject() }
            }
        })
        assertTrue(remote.containsKey(first))
        assertEquals(3, remote.size)
        val install = prefs.getString("install", "")!!
        val decoded = remote.mapValues { String(Base64.decode(it.value, Base64.DEFAULT)) }
        assertEquals("legacy\n", decoded.entries.single { it.key.startsWith("/contents/reports/$install/") }.value)
        assertEquals("build=121 version=1.1.0 old\n", decoded.entries.single { it.key.startsWith("/contents/reports/build-121/$install/") }.value)
        assertEquals("build=122 version=1.1.0 new\n", decoded.entries.single { it.key.startsWith("/contents/reports/build-122/$install/") }.value)
        assertTrue(queue.pending().isEmpty())
    }

    @Test fun versionedQueueClearRemovesAllBuilds() {
        val queue = Diagnostics.queue(ctx)
        queue.append("old\n", 121)
        queue.append("new\n", 122)
        queue.append("legacy\n")
        queue.clearPending()
        assertTrue(queue.pending().isEmpty())
    }

    @Test fun retainsOriginalPathsWhenMigratingLegacyCursor() {
        legacy.writeText("abc\ndef\nghi\n")
        prefs.edit().putLong("offset", 4).putLong("pendingEnd", 8).commit()
        val sent = mutableListOf<Pair<String, String>>()
        ReportSync.drainLegacy(legacy, prefs) { name, bytes -> sent.add(name to String(bytes)) }
        assertEquals(listOf("000000000004.txt" to "def\n", "000000000008.txt" to "ghi\n"), sent)
        assertFalse(legacy.exists())
    }

    @Test fun rejectedTokenIsRetainedAndCanRecoverWithoutReplacement() = runBlocking {
        assertFalse(ReportSync.upload(ctx) { _, _, _, _ -> throw ReportSync.HttpFailure(401) })
        assertTrue(prefs.getBoolean("reconnect", false))
        assertTrue(prefs.getBoolean("enabled", false))
        assertTrue(ReportSync.hasSavedCredential(ctx))
        assertFalse(ReportSync.upload(ctx) { _, _, token, _ ->
            assertEquals("device-test-only", token)
            JSONObject().put("private", true)
        })
        assertFalse(prefs.getBoolean("reconnect", true))
        assertTrue(ReportSync.upload(ctx) { _, _, _, _ -> throw ReportSync.HttpFailure(403, true) })
        assertFalse(prefs.getBoolean("reconnect", true))
    }

    @Test fun accessErrorsKeepTokenAndConnectionForRetry() = runBlocking {
        for (code in listOf(403, 404, 429, 503)) {
            assertTrue(ReportSync.upload(ctx) { _, _, token, _ ->
                assertEquals("device-test-only", token)
                throw ReportSync.HttpFailure(code)
            })
            assertTrue(prefs.getBoolean("enabled", false))
            assertFalse(prefs.getBoolean("reconnect", true))
            assertTrue(ReportSync.hasSavedCredential(ctx))
        }
    }

    @Test fun oldReconnectFlagRecoversWithOriginalCredential() = runBlocking {
        prefs.edit().putBoolean("reconnect", true).commit()
        assertFalse(ReportSync.upload(ctx) { _, _, token, _ ->
            assertEquals("device-test-only", token)
            JSONObject().put("private", true)
        })
        assertTrue(prefs.getBoolean("enabled", false))
        assertFalse(prefs.getBoolean("reconnect", true))
    }

    @Test fun disconnectDuringBatchCancelsJobsAndPreservesUnsentData() = runBlocking {
        Diagnostics.queue(ctx).append("pending\n")
        val started = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val work = async(Dispatchers.IO) {
            ReportSync.upload(ctx) { _, path, _, _ ->
                if (path.isEmpty()) JSONObject().put("private", true) else {
                    started.countDown()
                    check(resume.await(5, TimeUnit.SECONDS))
                    throw IOException("disconnected")
                }
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        ReportSync.schedule(ctx)
        assertTrue(ctx.getSystemService(JobScheduler::class.java).allPendingJobs.isNotEmpty())
        try { ReportSync.disconnect(ctx) } finally { resume.countDown() }
        assertFalse(work.await())
        assertFalse(CredentialStore(ctx, "report-credential", "gexor.report.v1").isSaved())
        assertEquals("Disconnected", prefs.getString("status", ""))
        assertTrue(ctx.getSystemService(JobScheduler::class.java).allPendingJobs.isEmpty())
        assertEquals(1, EventQueue(dir).pending().size)
    }

    @Test fun queueLimitPreservesExistingAndExplicitClearRemovesPending() {
        val isolated = File(ctx.noBackupFilesDir, "bounded-test")
        try {
            val queue = EventQueue(isolated, 8)
            assertTrue(queue.append("one\n"))
            assertFalse(queue.append("overflow\n"))
            assertEquals("one\n", queue.pending().single().readText())
            queue.clearPending()
            assertTrue(queue.pending().isEmpty())
        } finally { isolated.deleteRecursively() }
    }

    @Test fun updateCacheExpiresAtThirtyMinutesAndHandlesClockRollback() {
        assertTrue(cacheIsFresh(0))
        assertTrue(cacheIsFresh(1799999))
        assertFalse(cacheIsFresh(1800000))
        assertFalse(cacheIsFresh(-1))
    }
}
