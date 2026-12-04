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
import javax.net.ssl.HttpsURLConnection

object ReportSync {
    private const val api = "https://api.github.com/repos/sabbuchouhan1199-hub/GEXOR-CGDS"
    private const val jobId = 40461
    private const val periodicId = 40462
    private val uploads = Mutex()
    fun prefs(context: Context) = context.getSharedPreferences("report-sync", Context.MODE_PRIVATE)
    fun schedule(context: Context) {
        if (!prefs(context).getBoolean("enabled", false)) return
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val service = ComponentName(context, ReportJob::class.java)
        fun job(id: Int) = JobInfo.Builder(id, service).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        if (scheduler.getPendingJob(periodicId) == null)
            scheduler.schedule(job(periodicId).setPeriodic(15 * 60_000L).setPersisted(true).build())
        if (scheduler.getPendingJob(jobId) == null)
            scheduler.schedule(job(jobId).setMinimumLatency(15_000L).build())
    }

    private class HttpFailure(val status: Int) : Exception()
    private fun request(path: String, token: String, body: JSONObject? = null): JSONObject {
        val connection = URL(api + path).openConnection() as HttpsURLConnection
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
            if (code !in 200..299) throw HttpFailure(code)
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally { connection.disconnect() }
    }

    suspend fun upload(context: Context) = uploads.withLock {
        val prefs = prefs(context)
        if (!prefs.getBoolean("enabled", false)) return@withLock
        CredentialStore(context, diagnostics = true).withValue { bytes ->
            val token = String(requireNotNull(bytes), Charsets.UTF_8)
            check(request("", token).getBoolean("private")) { "Repository must be private" }
            val install = prefs.getString("install", null) ?: UUID.randomUUID().toString().also {
                check(prefs.edit().putString("install", it).commit())
            }
            val file = File(context.noBackupFilesDir, "p4-events.txt")
            if (!file.exists()) return@withValue
            RandomAccessFile(file, "r").use { input ->
                // Freeze each batch boundary before sending. A retry uses the identical path and bytes.
                var offset = prefs.getLong("offset", 0)
                val limit = synchronized(Diagnostics) { input.length() }
                while (offset < limit && prefs.getBoolean("enabled", false)) {
                    val end = prefs.getLong("pendingEnd", 0).takeIf { it > offset }
                        ?: run {
                            var boundary = minOf(limit, offset + 32768)
                            if (boundary < limit) {
                                input.seek(boundary)
                                while (boundary < limit && input.read() != 10) boundary++
                                if (boundary < limit) boundary++
                            }
                            check(prefs.edit().putLong("pendingEnd", boundary).commit())
                            boundary
                        }
                    val batch = ByteArray((end - offset).toInt())
                    input.seek(offset)
                    input.readFully(batch)
                    val path = "/contents/reports/" + install + "/" + offset.toString().padStart(12, '0') + ".txt"
                    val payload = JSONObject().put("message", "Save P4 device events")
                        .put("content", Base64.encodeToString(batch, Base64.NO_WRAP))
                    try {
                        request(path, token, payload)
                    } catch (error: HttpFailure) {
                        if (error.status != 422 && error.status != 409) throw error
                        val existing = request(path, token).getString("content")
                        check(Base64.decode(existing, Base64.DEFAULT).contentEquals(batch))
                    }
                    check(prefs.edit().putLong("offset", end).remove("pendingEnd")
                        .putString("status", "Last synced " + java.time.Instant.now()).commit())
                    offset = end
                }
            }
        }
    }
}

class ReportJob : JobService() {
    private val tasks = mutableMapOf<Int, Job>()
    override fun onStartJob(params: JobParameters): Boolean {
        tasks[params.jobId] = CoroutineScope(Dispatchers.Main).launch {
            val retry = try {
                withContext(Dispatchers.IO) { ReportSync.upload(applicationContext) }
                false
            } catch (c: CancellationException) { throw c }
            catch (_: Exception) {
                ReportSync.prefs(applicationContext).edit().putString("status",
                    "Sync pending. Check connection, token expiry and repository access.").apply()
                true
            }
            tasks.remove(params.jobId)
            jobFinished(params, retry)
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        tasks.remove(params.jobId)?.cancel()
        return true
    }
}
