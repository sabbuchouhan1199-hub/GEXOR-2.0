package com.gexor.runtime

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Base64
import com.gexor.runtime.data.credentials.CredentialStore
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import androidx.core.content.edit
import android.content.SharedPreferences

object ReportSync {
    private const val api = "https://api.github.com/repos/sabbuchouhan1199-hub/GEXOR-CGDS"
    private const val jobId = 40461
    private const val periodicId = 40462
    private val uploads = Mutex()
    private var generation = 0L
    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS).build()
    private var active: Call? = null
    fun prefs(context: Context) = context.getSharedPreferences("report-sync", Context.MODE_PRIVATE)
    @Synchronized fun connect(context: Context, value: String, enqueue: (Context) -> Unit = ::schedule) {
        CredentialStore(context, "report-credential", "gexor.report.v1").save(value)
        generation++
        active?.cancel()
        prefs(context).commitChecked { putBoolean("enabled", true).putBoolean("reconnect", false).putString("status", "Waiting for sync") }
        enqueue(context)
    }
    suspend fun clearLocalReports(context: Context) = uploads.withLock {
        synchronized(this) {
            check(!prefs(context).getBoolean("enabled", false)) { "Disconnect first" }
            Diagnostics.queue(context).clearPending()
            val legacy = File(context.noBackupFilesDir, "p4-events.txt")
            if (legacy.exists()) check(legacy.delete())
            prefs(context).commitChecked { remove("offset").remove("pendingEnd") }
        }
    }
    // Core KTX edit(commit = true) discards the Boolean commit result.
    // Durable queue checkpoints must fail if preferences cannot be persisted.
    @android.annotation.SuppressLint("UseKtx")
    private inline fun SharedPreferences.commitChecked(change: SharedPreferences.Editor.() -> Unit) {
        val editor = edit()
        editor.change()
        check(editor.commit())
    }
    private fun cancelJobs(context: Context) {
        context.getSystemService(JobScheduler::class.java).apply { cancel(jobId); cancel(periodicId) }
    }
    @Synchronized fun disconnect(context: Context) {
        generation++
        prefs(context).commitChecked { putBoolean("enabled", false).putBoolean("reconnect", false).putString("status", "Disconnected") }
        cancelJobs(context)
        active?.cancel()
        CredentialStore(context, "report-credential", "gexor.report.v1").remove()
    }
    @Synchronized fun schedule(context: Context) {
        if (!prefs(context).getBoolean("enabled", false)) return
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val service = ComponentName(context, ReportJob::class.java)
        fun job(id: Int) = JobInfo.Builder(id, service).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        if (scheduler.getPendingJob(periodicId) == null)
            check(scheduler.schedule(job(periodicId).setPeriodic(15 * 60_000L, 5 * 60_000L).setPersisted(true).build()) == JobScheduler.RESULT_SUCCESS)
        if (!prefs(context).getBoolean("reconnect", false) && scheduler.getPendingJob(jobId) == null)
            check(scheduler.schedule(job(jobId).setMinimumLatency(120_000L).build()) == JobScheduler.RESULT_SUCCESS)
    }

    internal class HttpFailure(val status: Int, val rateLimited: Boolean = false) : Exception()
    internal fun needsReconnect(error: HttpFailure) = !error.rateLimited && error.status == 401
    private class MissingCredential : Exception()
    private class UnreadableCredential(cause: Exception) : Exception(cause)
    private class UnsafeRepository : Exception()

    // The saved credential is authoritative; a transport error must never remove it.
    fun hasSavedCredential(context: Context): Boolean = CredentialStore(context, "report-credential", "gexor.report.v1").isSaved()
    private suspend fun request(epoch: Long, path: String, token: String, body: JSONObject? = null): JSONObject {
        val builder = Request.Builder().url(api + path)
            .header("Authorization", "Bearer " + token)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "GEXOR-Android")
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (body != null) builder.put(body.toString().toRequestBody("application/json".toMediaType()))
        val call = client.newCall(builder.build())
        synchronized(this) {
            if (generation != epoch) throw CancellationException("Connection changed")
            active = call
        }
        try {
            return suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resumeWith(Result.failure(e))
                    }
                    override fun onResponse(call: Call, response: Response) {
                        val result = runCatching {
                            response.use {
                                if (!it.isSuccessful) {
                                    val limited = it.code == 429 || it.header("Retry-After") != null ||
                                        it.header("X-RateLimit-Remaining") == "0" ||
                                        (it.code == 403 && it.body.string().contains("rate limit", true))
                                    throw HttpFailure(it.code, limited)
                                }
                                JSONObject(it.body.string())
                            }
                        }
                        continuation.resumeWith(result)
                    }
                })
            }
        } finally {
            synchronized(this) { if (active === call) active = null }
        }
    }

    internal inline fun drainLegacy(file: File, prefs: SharedPreferences, send: (String, ByteArray) -> Unit) {
        if (!file.exists()) return
        RandomAccessFile(file, "r").use { input ->
            val limit = input.length()
            var offset = prefs.getLong("offset", 0)
            require(offset in 0..limit)
            while (offset < limit) {
                val end = prefs.getLong("pendingEnd", 0).takeIf { it > offset } ?: run {
                    var boundary = minOf(limit, offset + 32768)
                    input.seek(boundary)
                    while (boundary < limit) {
                        boundary++
                        if (input.read() == 10) break
                    }
                    prefs.commitChecked { putLong("pendingEnd", boundary) }
                    boundary
                }
                require(end <= limit)
                input.seek(offset)
                val bytes = ByteArray((end - offset).toInt())
                input.readFully(bytes)
                send(offset.toString().padStart(12, '0') + ".txt", bytes)
                prefs.commitChecked { putLong("offset", end).remove("pendingEnd") }
                offset = end
            }
        }
        check(file.delete())
    }

    internal fun reportPath(install: String, name: String): String {
        val build = Regex("^build-([1-9][0-9]*)-[0-9]+-[0-9a-f-]+\\.txt$").matchEntire(name)?.groupValues?.get(1)
        // Do not move existing unversioned paths: they may already have been accepted remotely.
        return if (build == null) "/contents/reports/$install/$name" else "/contents/reports/build-$build/$install/$name"
    }

    suspend fun upload(context: Context): Boolean = upload(context, ::request)

    internal suspend fun upload(context: Context, exchange: suspend (Long, String, String, JSONObject?) -> JSONObject): Boolean = uploads.withLock {
        val prefs = prefs(context)
        val epoch = synchronized(this) {
            if (!prefs.getBoolean("enabled", false)) return@withLock false
            generation
        }
        val job = currentCoroutineContext().job
        try {
            val vault = CredentialStore(context, "report-credential", "gexor.report.v1")
            val saved = try { vault.isSaved() } catch (e: Exception) { throw UnreadableCredential(e) }
            if (!saved) throw MissingCredential()
            val token = vault.withValue { bytes -> bytes?.toString(Charsets.UTF_8) ?: throw MissingCredential() }
            run {
                if (!exchange(epoch, "", token, null).getBoolean("private")) throw UnsafeRepository()
                synchronized(this) {
                    if (epoch != generation) throw CancellationException("Connection changed")
                    prefs.edit { putBoolean("reconnect", false).putString("status", "Connection verified · Syncing") }
                }
                val install = prefs.getString("install", null) ?: UUID.randomUUID().toString().also {
                    prefs.commitChecked { putString("install", it) }
                }
                var sent = false
                suspend fun send(name: String, batch: ByteArray) {
                    job.ensureActive()
                    val path = reportPath(install, name)
                    val label = path.removePrefix("/contents/reports/").substringBefore("/").takeIf { it.startsWith("build-") } ?: "legacy-unversioned"
                    val payload = JSONObject().put("message", "Save device events [$label]")
                        .put("content", Base64.encodeToString(batch, Base64.NO_WRAP))
                    try { exchange(epoch, path, token, payload) }
                    catch (e: HttpFailure) {
                        if (e.status != 422 && e.status != 409) throw e
                        val existing = exchange(epoch, path, token, null).getString("content")
                        check(Base64.decode(existing, Base64.DEFAULT).contentEquals(batch))
                    }
                    job.ensureActive()
                    synchronized(this) { if (epoch != generation) throw CancellationException("Connection changed") }
                    sent = true
                }
                drainLegacy(File(context.noBackupFilesDir, "p4-events.txt"), prefs) { name, bytes -> send(name, bytes) }
                for (file in Diagnostics.queue(context).pending()) {
                    send(file.name, file.readBytes())
                    job.ensureActive()
                    synchronized(this) {
                        if (epoch != generation) throw CancellationException("Connection changed")
                        check(file.delete())
                    }
                }
                synchronized(this) {
                    if (epoch == generation) {
                        prefs.edit {
                            if (sent) {
                                val now = java.time.Instant.now().toString()
                                putString("lastSuccessfulSync", now).putString("status", "Last synced " + now)
                            } else {
                                val previous = prefs.getString("status", "").orEmpty()
                                if (!prefs.contains("lastSuccessfulSync") && previous.startsWith("Last synced "))
                                    putString("lastSuccessfulSync", previous.removePrefix("Last synced "))
                                putString("status", "Connected · No pending reports")
                            }
                        }
                    }
                }
            }
            false
        } catch (cancel: CancellationException) {
            job.ensureActive()
            false
        } catch (e: Exception) {
            job.ensureActive()
            synchronized(this) {
                if (epoch != generation) return@withLock false
                val reconnect = e is HttpFailure && needsReconnect(e) || e is MissingCredential || e is UnreadableCredential || e is UnsafeRepository
                val status = when {
                    e is MissingCredential -> "No saved token. Enter a token to connect."
                    e is UnreadableCredential -> "Saved credential unavailable. Retry or replace if necessary."
                    e is UnsafeRepository -> "Sync paused: repository must remain private."
                    e is HttpFailure && needsReconnect(e) -> "GitHub rejected the saved token (401). Retained; retry or replace if expired."
                    e is HttpFailure && !e.rateLimited && e.status in listOf(403, 404) -> "Repository access unavailable. Saved token retained; will retry."
                    else -> "Upload pending. Saved token retained; will retry automatically."
                }
                prefs.edit { putBoolean("reconnect", reconnect).putString("status", status) }
                // Keep the periodic job. Old persisted reconnect flags can recover using the same token.
                !reconnect
            }
        }
    }
}

class ReportJob : JobService() {
    private val tasks = mutableMapOf<Int, Job>()
    override fun onStartJob(params: JobParameters): Boolean {
        tasks[params.jobId] = CoroutineScope(Dispatchers.Main).launch {
            val retry = withContext(Dispatchers.IO) { ReportSync.upload(applicationContext) }
            tasks.remove(params.jobId)
            jobFinished(params, retry)
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        tasks.remove(params.jobId)?.cancel()
        val prefs = ReportSync.prefs(this)
        return prefs.getBoolean("enabled", false) && (params.jobId == 40462 || !prefs.getBoolean("reconnect", false))
    }
}
