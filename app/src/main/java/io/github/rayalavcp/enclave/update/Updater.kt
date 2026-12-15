package io.github.rayalavcp.enclave.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import io.github.rayalavcp.enclave.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** A build published on GitHub (the "apk" branch's version.json). */
data class Release(val versionCode: Int, val versionName: String, val commit: String, val sha256: String, val size: Long, val notes: String,
                   /** File name on the apk branch. Each version has its own, so a cached old file can't be mixed up with new version.json. */
                   val apk: String = "Enclave.apk")

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val latest: Release?) : UpdateState
    data class Available(val release: Release) : UpdateState
    /** Android needs "Install unknown apps" allowed for Enclave first. */
    data class NeedsPermission(val release: Release) : UpdateState
    data class Downloading(val release: Release, val percent: Int) : UpdateState
    data object Installing : UpdateState
    /** Android wants the user to confirm; [opened] once its screen has been shown. */
    data class Confirm(val intent: Intent, val opened: Boolean = false) : UpdateState
    /** [canRetryWithInstaller]: the verified file is still here and can go to Android's installer app instead. */
    data class Failed(val message: String, val canRetryWithInstaller: Boolean = false) : UpdateState
}

/**
 * Updates Enclave from its GitHub repository:
 * 1. reads version.json from the "apk" branch,
 * 2. downloads Enclave.apk and checks its size and SHA-256 against version.json,
 * 3. checks the file is Enclave, newer, and signed with the same key as this app,
 * 4. hands it to Android's package installer, which asks you to confirm.
 * Android itself also refuses any update not signed with the installed app's key.
 */
object Updater {
    const val CURRENT_VERSION = BuildConfig.VERSION_NAME
    const val CURRENT_CODE = BuildConfig.VERSION_CODE
    private const val MAX_JSON = 16 * 1024
    private const val MAX_APK = 150L * 1024 * 1024
    private const val UPDATES_DIR = "updates"
    private const val APK_FILE = "Enclave.apk"

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    internal fun report(s: UpdateState) { _state.value = s }

    /** Looks for a newer build. Never throws; the result is in [state]. */
    suspend fun check(context: Context): UpdateState = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Checking
        File(context.cacheDir, UPDATES_DIR).listFiles()?.forEach { it.delete() } // leftovers from an earlier update
        val result = runCatching {
            val release = parse(fetchText(BuildConfig.UPDATE_BASE + "version.json"))
            when {
                release.versionCode <= CURRENT_CODE -> UpdateState.UpToDate(release)
                !context.packageManager.canRequestPackageInstalls() -> UpdateState.NeedsPermission(release)
                else -> UpdateState.Available(release)
            }
        }.getOrElse { UpdateState.Failed("Couldn't check for updates. Check your connection.") }
        _state.value = result
        result
    }

    /** Downloads, verifies and installs [release]. */
    suspend fun install(context: Context, release: Release) = withContext(Dispatchers.IO) {
        if (!context.packageManager.canRequestPackageInstalls()) { _state.value = UpdateState.NeedsPermission(release); return@withContext }
        val dir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val apk = File(dir, APK_FILE)
        try {
            _state.value = UpdateState.Downloading(release, 0)
            download(BuildConfig.UPDATE_BASE + release.apk, apk, release)
            verify(context, apk, release)
        } catch (e: Exception) {
            apk.delete()
            _state.value = UpdateState.Failed(e.message ?: "The update failed")
            return@withContext
        }
        _state.value = UpdateState.Installing
        try {
            commit(context, apk)
        } catch (e: Exception) {
            // Some phones refuse installer sessions; Android's installer app is the fallback.
            if (!installWithInstallerApp(context)) {
                _state.value = UpdateState.Failed(e.message ?: "Android refused the update", canRetryWithInstaller = true)
            }
        }
    }

    /** Hands the downloaded, verified update to Android's installer app. False if there's none. */
    fun installWithInstallerApp(context: Context): Boolean {
        val apk = File(File(context.cacheDir, UPDATES_DIR), APK_FILE)
        if (!apk.exists()) { _state.value = UpdateState.Failed("Download the update again"); return false }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".updates", apk)
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(view) }
            .onSuccess { _state.value = UpdateState.Installing }
            .isSuccess
    }

    // ── Network ───────────────────────────────────────────────

    private fun open(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Updates must use HTTPS" }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            setRequestProperty("Cache-Control", "no-cache")
        }
    }

    private fun fetchText(url: String): String {
        val c = open(url)
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            val out = java.io.ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buf = ByteArray(4096)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    check(out.size() <= MAX_JSON) { "version.json too large" }
                }
            }
            return out.toString("UTF-8")
        } finally { c.disconnect() }
    }

    private fun download(url: String, to: File, release: Release) {
        require(release.size in 1..MAX_APK) { "Unexpected update size" }
        val c = open(url)
        try {
            check(c.responseCode == 200) { "Download failed (HTTP ${c.responseCode})" }
            var done = 0L
            var lastPercent = -1
            c.inputStream.use { input ->
                to.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        done += n
                        check(done <= release.size) { "Download is larger than expected" }
                        out.write(buf, 0, n)
                        val p = (done * 100 / release.size).toInt()
                        if (p != lastPercent) { lastPercent = p; _state.value = UpdateState.Downloading(release, p) }
                    }
                }
            }
            check(done == release.size) { "Download incomplete" }
        } finally { c.disconnect() }
    }

    // ── Checks ────────────────────────────────────────────────

    private fun verify(context: Context, apk: File, release: Release) {
        check(sha256(apk).equals(release.sha256, ignoreCase = true)) { "Download damaged (checksum mismatch)" }
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val info = pm.getPackageArchiveInfo(apk.path, flags) ?: error("Not a valid app file")
        check(info.packageName == context.packageName) { "That file isn't Enclave" }
        check(info.longVersionCode > CURRENT_CODE) { "That build isn't newer" }
        val mine = pm.getPackageInfo(context.packageName, flags).signingInfo?.apkContentsSigners.orEmpty().map { it.toCharsString() }.toSet()
        val theirs = info.signingInfo?.apkContentsSigners.orEmpty().map { it.toCharsString() }.toSet()
        check(mine.isNotEmpty() && mine == theirs) {
            "This build was signed with a different key, so Android won't install it over your Enclave"
        }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    // ── Install ───────────────────────────────────────────────

    private fun commit(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("Enclave.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName)
            // Mutable: the installer adds the result to it. Explicit, so only our receiver gets it.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
        }
        // The file stays until the next check, in case the installer app is needed instead.
    }

    fun parse(json: String): Release {
        val o = JSONObject(json)
        val sha = o.getString("sha256")
        require(Regex("[0-9a-fA-F]{64}").matches(sha)) { "Bad checksum" }
        return Release(
            versionCode = o.getInt("versionCode"),
            versionName = o.getString("versionName").take(30),
            commit = o.optString("commit").take(12),
            sha256 = sha,
            size = o.getLong("size"),
            notes = o.optString("notes").take(500),
            apk = o.optString("apk", "Enclave.apk").also {
                require(Regex("[A-Za-z0-9._-]{1,64}\\.apk").matches(it) && ".." !in it) { "Bad file name" }
            },
        )
    }
}
