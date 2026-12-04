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
import java.net.URL
import java.util.UUID
import android.content.SharedPreferences
import javax.net.ssl.HttpsURLConnection

object ReportSync {
    private const val api = "https://api.github.com/repos/sabbuchouhan1199-hub/GEXOR-CGDS"
    private const val jobId = 40461
    private const val periodicId = 40462
    private val uploads = Mutex()
    private var generation = 0L
    private var active: HttpsURLConnection? = null
    fun prefs(context: Context) = context.getSharedPreferences("report-sync", Context.MODE_PRIVATE)
    @Synchronized fun connect(context: Context, value: String, enqueue: (Context) -> Unit = ::schedule) {
        CredentialStore(context, diagnostics = true).save(value)
        generation++
        active?.disconnect()
        check(prefs(context).edit().putBoolean("enabled", true).putBoolean("reconnect", false)
            .putString("status", "Waiting for sync").commit())
        enqueue(context)
    }
    suspend fun clearLocalReports(context: Context) = uploads.withLock {
        synchronized(this) {
            check(!prefs(context).getBoolean("enabled", false)) { "Disconnect first" }
            Diagnostics.queue(context).clearPending()
            val legacy = File(context.noBackupFilesDir, "p4-events.txt")
            if (legacy.exists()) check(legacy.delete())
            check(prefs(context).edit().remove("offset").remove("pendingEnd").commit())
        }
    }
    private fun cancelJobs(context: Context) {
        context.getSystemService(JobScheduler::class.java).apply { cancel(jobId); cancel(periodicId) }
    }
    @Synchronized fun disconnect(context: Context) {
        generation++
        check(prefs(context).edit().putBoolean("enabled", false).putBoolean("reconnect", false)
            .putString("status", "Disconnected").commit())
        cancelJobs(context)
        active?.disconnect()
        CredentialStore(context, diagnostics = true).remove()
    }
    @Synchronized fun schedule(context: Context) {
        if (!prefs(context).getBoolean("enabled", false) || prefs(context).getBoolean("reconnect", false)) return
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val service = ComponentName(context, ReportJob::class.java)
        fun job(id: Int) = JobInfo.Builder(id, service).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        if (scheduler.getPendingJob(periodicId) == null)
            check(scheduler.schedule(job(periodicId).setPeriodic(15 * 60_000L, 5 * 60_000L).setPersisted(true).build()) == JobScheduler.RESULT_SUCCESS)
        if (scheduler.getPendingJob(jobId) == null)
            check(scheduler.schedule(job(jobId).setMinimumLatency(120_000L).build()) == JobScheduler.RESULT_SUCCESS)
    }

    internal class HttpFailure(val status: Int, val rateLimited: Boolean = false) : Exception()
    internal fun needsReconnect(error: HttpFailure) = !error.rateLimited && error.status in listOf(401, 403, 404)
    private fun request(epoch: Long, path: String, token: String, body: JSONObject? = null): JSONObject {
        val connection = URL(api + path).openConnection() as HttpsURLConnection
        synchronized(this) {
            if (generation != epoch) throw CancellationException("Connection changed")
            active = connection
        }
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("Authorization", "Bearer " + token)
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (body != null) {
                connection.requestMethod = "PUT"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val limited = code == 429 || connection.getHeaderField("Retry-After") != null ||
                    connection.getHeaderField("X-RateLimit-Remaining") == "0" ||
                    (code == 403 && connection.errorStream?.bufferedReader()?.use { it.readText() }?.contains("rate limit", true) == true)
                throw HttpFailure(code, limited)
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
            synchronized(this) { if (active === connection) active = null }
        }
    }

    internal fun drainLegacy(file: File, prefs: SharedPreferences, send: (String, ByteArray) -> Unit) {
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
                    check(prefs.edit().putLong("pendingEnd", boundary).commit())
                    boundary
                }
                require(end <= limit)
                input.seek(offset)
                val bytes = ByteArray((end - offset).toInt())
                input.readFully(bytes)
                send(offset.toString().padStart(12, '0') + ".txt", bytes)
                check(prefs.edit().putLong("offset", end).remove("pendingEnd").commit())
                offset = end
            }
        }
        check(file.delete())
    }

    suspend fun upload(context: Context): Boolean = upload(context, ::request)

    internal suspend fun upload(context: Context, exchange: (Long, String, String, JSONObject?) -> JSONObject): Boolean = uploads.withLock {
        val prefs = prefs(context)
        val epoch = synchronized(this) {
            if (!prefs.getBoolean("enabled", false) || prefs.getBoolean("reconnect", false)) return@withLock false
            generation
        }
        val job = currentCoroutineContext().job
        try {
            CredentialStore(context, diagnostics = true).withValue { bytes ->
                val token = bytes?.toString(Charsets.UTF_8) ?: throw HttpFailure(401)
                if (!exchange(epoch, "", token, null).getBoolean("private")) throw HttpFailure(403)
                val install = prefs.getString("install", null) ?: UUID.randomUUID().toString().also {
                    check(prefs.edit().putString("install", it).commit())
                }
                var sent = false
                fun send(name: String, batch: ByteArray) {
                    job.ensureActive()
                    val path = "/contents/reports/" + install + "/" + name
                    val payload = JSONObject().put("message", "Save device events")
                        .put("content", Base64.encodeToString(batch, Base64.NO_WRAP))
                    try { exchange(epoch, path, token, payload) }
                    catch (e: HttpFailure) {
                        if (e.status != 422 && e.status != 409) throw e
                        val existing = exchange(epoch, path, token, null).getString("content")
                        check(Base64.decode(existing, Base64.DEFAULT).contentEquals(batch))
                    }
                    sent = true
                }
                drainLegacy(File(context.noBackupFilesDir, "p4-events.txt"), prefs, ::send)
                Diagnostics.queue(context).drain(::send)
                synchronized(this) {
                    if (sent && epoch == generation) prefs.edit().putString("status", "Last synced " + java.time.Instant.now()).apply()
                }
            }
            false
        } catch (cancel: CancellationException) {
            job.ensureActive()
            false
        } catch (e: Exception) {
            synchronized(this) {
                if (epoch != generation) return@withLock false
                val reconnect = e is HttpFailure && needsReconnect(e)
                prefs.edit().putBoolean("reconnect", reconnect).putString("status",
                    if (reconnect) "Reconnect: check token and private repository access."
                    else "Upload pending. Will retry automatically.").apply()
                if (reconnect) cancelJobs(context)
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
        return prefs.getBoolean("enabled", false) && !prefs.getBoolean("reconnect", false)
    }
}
