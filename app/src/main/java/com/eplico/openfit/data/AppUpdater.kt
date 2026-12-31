package com.eplico.openfit.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.eplico.openfit.core.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The newest release on GitHub: its version, what's in it, and where its APK is. */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkBytes: Long,
)

/**
 * Updates the app from the repository's GitHub releases: each release carries OpenFit.apk, signed
 * with the same key as this build, so it installs over this app and keeps its data. The network is
 * only used when the person asks to check for updates.
 */
class AppUpdater(private val context: Context) {

    val currentVersion: String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    /** The latest release, or null when there is none yet. */
    suspend fun latestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val connection = open(LATEST_RELEASE_URL)
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> parseRelease(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("GitHub answered ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    fun isNewer(release: ReleaseInfo): Boolean = AppVersion.isNewer(release.version, currentVersion)

    /** Downloads the release's APK into the cache, reporting progress from 0 to 1, and returns its content URI. */
    suspend fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val target = File(dir, APK_NAME)
        val partial = File(dir, "$APK_NAME.part")
        val connection = open(release.apkUrl)
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download failed (${connection.responseCode})")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkBytes
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
        } finally {
            connection.disconnect()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
    }

    /** Whether Android lets this app open the installer (the person allows it once in Settings). */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** The system page where the person lets OpenFit install apps. */
    fun allowInstallsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Opens Android's installer on a downloaded APK. */
    fun installIntent(apk: Uri): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(apk, APK_MIME_TYPE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OpenFit/$currentVersion")
        }

    companion object {
        const val RELEASES_PAGE = "https://github.com/Eplico/OpenFit/releases/latest"
        private const val LATEST_RELEASE_URL = "https://api.github.com/repos/Eplico/OpenFit/releases/latest"
        const val APK_NAME = "OpenFit.apk"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        /** Cache folder the downloaded APK goes in; keep in sync with res/xml/file_paths.xml. */
        const val UPDATES_DIR = "updates"

        /** Reads GitHub's "latest release" JSON; null if it has no OpenFit.apk. */
        fun parseRelease(json: String): ReleaseInfo? {
            val release = JSONObject(json)
            val assets = release.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name") == APK_NAME) {
                    return ReleaseInfo(
                        version = release.optString("tag_name").removePrefix("v"),
                        notes = release.optString("body").trim(),
                        apkUrl = asset.getString("browser_download_url"),
                        apkBytes = asset.optLong("size"),
                    )
                }
            }
            return null
        }
    }
}
