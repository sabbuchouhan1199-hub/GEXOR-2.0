package com.gexor.runtime.updates

import androidx.core.content.edit
import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

private const val repo = "sabbuchouhan1199-hub/GEXOR-2.0"
private const val apkName = "GEXOR-Update.apk"
private const val maxBytes = 128L * 1024 * 1024

data class UpdateRelease(val build: Long, val url: String, val digest: String, val size: Long, val development: Boolean = false)

internal fun cacheIsFresh(age: Long, development: Boolean = false) =
    age in 0L until (if (development) 60_000L else 30 * 60_000L)

internal fun parseRelease(json: JSONObject): UpdateRelease {
    require(!json.optBoolean("draft"))
    val tag = json.getString("tag_name")
    require(tag.matches(Regex("build-[1-9][0-9]*")))
    val assets = json.getJSONArray("assets")
    val asset = (0 until assets.length()).map { assets.getJSONObject(it) }.single { it.getString("name") == apkName }
    val url = "https://github.com/$repo/releases/download/$tag/$apkName"
    require(asset.getString("browser_download_url") == url)
    val digest = asset.getString("digest")
    require(digest.matches(Regex("sha256:[0-9a-f]{64}")))
    val size = asset.getLong("size")
    require(size in 1..maxBytes)
    return UpdateRelease(tag.removePrefix("build-").toLong(), url, digest.removePrefix("sha256:"), size, json.optBoolean("prerelease"))
}

// Only valid immutable build tags and verified asset metadata can be selected.
internal fun selectDevelopmentRelease(releases: JSONArray): JSONObject =
    (0 until releases.length()).mapNotNull { index ->
        val json = releases.optJSONObject(index) ?: return@mapNotNull null
        runCatching { parseRelease(json) to json }.getOrNull()
    }.maxWithOrNull(compareBy<Pair<UpdateRelease, JSONObject>> { it.first.build }
        .thenBy { !it.first.development })?.second
        ?: throw IllegalArgumentException("No valid update release")

@Suppress("DEPRECATION")
private fun PackageInfo.buildNumber() = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()

@Suppress("DEPRECATION")
class AppUpdates(private val app: Application) : AndroidViewModel(app) {
    val installed = app.packageManager.getPackageInfo(app.packageName, 0).buildNumber()
    var available by mutableStateOf<UpdateRelease?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var downloading by mutableStateOf(false)
        private set
    var status by mutableStateOf("Checking for updates…")
        private set
    var installFile by mutableStateOf<File?>(null)
        private set
    private val folder = File(app.cacheDir, "updates")

    private fun connection(url: String) = (URL(url).openConnection() as HttpsURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 30000
        setRequestProperty("User-Agent", "GEXOR-Android")
        useCaches = false
    }

    private val cache = app.getSharedPreferences("update-checks", 0)
    private var developmentEnabled by mutableStateOf(cache.getBoolean("developmentUpdates", false))
    val developmentUpdates: Boolean get() = developmentEnabled
    private var lastAttempt = -60_000L

    fun setDevelopmentUpdates(enabled: Boolean) {
        if (checking || downloading || installFile != null || enabled == developmentUpdates) return
        developmentEnabled = enabled
        cache.edit {
            putBoolean("developmentUpdates", enabled)
            remove("release")
            remove("checkedAt")
        }
        available = null
        check()
    }
    fun checkAutomatically() {
        val age = System.currentTimeMillis() - cache.getLong("checkedAt", 0)
        if (cacheIsFresh(age, developmentUpdates)) {
            val cached = runCatching { parseRelease(JSONObject(cache.getString("release", "")!!)) }.getOrNull()
            if (cached != null) {
                if (!checking && !downloading && installFile == null) showRelease(cached)
                return
            }
        }
        if (android.os.SystemClock.elapsedRealtime() - lastAttempt >= 60_000L) check()
    }

    private fun showRelease(release: UpdateRelease) {
        available = release.takeIf { it.build > installed }
        status = if (available == null) "Up to date" else (if (release.development) "Development update available · build " else "Update available · build ") + release.build
    }

    fun check() {
        if (checking || downloading || installFile != null) return
        lastAttempt = android.os.SystemClock.elapsedRealtime()
        checking = true
        status = "Checking for updates…"
        val includeDevelopment = developmentUpdates
        viewModelScope.launch {
            try {
                val release = withContext(Dispatchers.IO) {
                    val endpoint = if (includeDevelopment) "releases?per_page=100" else "releases/latest"
                    val http = connection("https://api.github.com/repos/$repo/$endpoint")
                    try {
                        http.setRequestProperty("Accept", "application/vnd.github+json")
                        http.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                        val code = http.responseCode
                        if (code !in 200..299) throw java.io.IOException("Release HTTP $code")
                        val json = http.inputStream.bufferedReader().use { it.readText() }
                        val selected = if (includeDevelopment) selectDevelopmentRelease(JSONArray(json)) else JSONObject(json)
                        parseRelease(selected).also {
                            require(includeDevelopment || !it.development)
                            cache.edit {
                                putString("release", selected.toString())
                                putLong("checkedAt", System.currentTimeMillis())
                            }
                        }
                    } finally { http.disconnect() }
                }
                showRelease(release)
            } catch (e: CancellationException) { throw e }
            catch (error: Exception) {
                android.util.Log.w("GEXOR-Update", "Release check failed: " + error.javaClass.simpleName + " " + (error.message?.take(160) ?: ""))
                status = "Could not check for updates. Try again."
            }
            finally { checking = false }
        }
    }

    fun download() {
        val release = available ?: return
        if (checking || downloading || installFile != null) return
        downloading = true
        status = "Downloading update…"
        viewModelScope.launch {
            try {
                installFile = withContext(Dispatchers.IO) { fetchApk(release) }
                status = "Ready to install"
            } catch (e: CancellationException) { throw e }
            catch (error: Exception) {
                android.util.Log.w("GEXOR-Update", "Update download failed: " + error.javaClass.simpleName)
                status = "Could not download or verify the update. Try again."
            }
            finally { downloading = false }
        }
    }

    private fun fetchApk(release: UpdateRelease): File {
        folder.mkdirs()
        val file = File(folder, "build-" + release.build + ".apk")
        if (file.isFile && verify(file, release)) return file
        val part = File.createTempFile("download-", ".apk", folder)
        val http = connection(release.url)
        try {
            http.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(16384)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= release.size)
                        out.write(buffer, 0, n)
                    }
                }
            }
            check(verify(part, release))
            check(part.renameTo(file))
            folder.listFiles()?.filter { it != file && it.extension == "apk" }?.forEach { it.delete() }
            return file
        } finally { http.disconnect(); part.delete() }
    }

    private fun verify(file: File, release: UpdateRelease): Boolean {
        if (file.length() != release.size) return false
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16384)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                hash.update(buffer, 0, n)
            }
        }
        if (hash.digest().joinToString("") { "%02x".format(it) } != release.digest) return false
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = app.packageManager.getPackageArchiveInfo(file.path, flags) ?: return false
        val current = app.packageManager.getPackageInfo(app.packageName, flags)
        fun signers(info: PackageInfo) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            info.signingInfo?.apkContentsSigners?.toSet().orEmpty() else info.signatures?.toSet().orEmpty()
        val expected = signers(current)
        return archive.packageName == app.packageName && archive.buildNumber() == release.build &&
            release.build > installed && expected.isNotEmpty() && signers(archive) == expected
    }

    fun installerResult(message: String) {
        installFile = null
        status = message
    }
}
