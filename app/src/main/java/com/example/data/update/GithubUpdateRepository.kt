package com.example.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Locale

data class GithubReleaseInfo(
    val tagName: String,
    val title: String,
    val body: String,
    val publishedAtMillis: Long,
    val htmlUrl: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val buildNumber: Int?
)

enum class UpdateStage {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    PERMISSION_REQUIRED,
    ERROR
}

data class UpdateUiState(
    val stage: UpdateStage = UpdateStage.IDLE,
    val release: GithubReleaseInfo? = null,
    val showDialog: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkPath: String? = null,
    val errorMessage: String? = null,
    val statusNote: String? = null,
    val repoSlug: String = ""
)

object GithubUpdateHelper {

    private val slugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val ciTagRegex = Regex("""debug-apk-build-(\d+)(?:-\d+)?""")
    private val ciTitleRegex = Regex("""Build\s+#(\d+)""")

    /**
     * Normalizes user input such as "owner/repo", "https://github.com/owner/repo",
     * "https://github.com/owner/repo/releases", or "github.com/owner/repo.git"
     * into a canonical "owner/repo" slug. Returns null if invalid.
     */
    fun normalizeRepoSlug(raw: String): String? {
        var cleaned = raw.trim()
        if (cleaned.isEmpty()) return null

        cleaned = cleaned
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")

        if (cleaned.startsWith("github.com/", ignoreCase = true)) {
            cleaned = cleaned.substring("github.com/".length)
        } else if (cleaned.equals("github.com", ignoreCase = true)) {
            return null
        }

        cleaned = cleaned.trim('/')
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        val candidate = "$owner/$repo"
        return candidate.takeIf { slugRegex.matches(it) }
    }

    fun extractBuildNumber(tagName: String, title: String = ""): Int? {
        ciTagRegex.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        ciTitleRegex.find(title)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return null
    }

    fun parseReleaseJson(json: String): GithubReleaseInfo? {
        if (json.isBlank()) return null
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (obj.optBoolean("draft", false)) return null

        val tagName = obj.optString("tag_name").trim()
        if (tagName.isEmpty()) return null

        val title = obj.optString("name").trim().ifEmpty { tagName }
        val body = obj.optString("body").trim()
        val htmlUrl = obj.optString("html_url").trim()

        val publishedStr = obj.optString("published_at").trim()
            .ifEmpty { obj.optString("created_at").trim() }
        val publishedMillis = runCatching { Instant.parse(publishedStr).toEpochMilli() }.getOrDefault(0L)

        val assets = obj.optJSONArray("assets") ?: return null
        var apkName: String? = null
        var apkUrl: String? = null
        var apkSize = 0L

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name").trim()
            val url = asset.optString("browser_download_url").trim()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                apkName = name
                apkUrl = url
                apkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                break
            }
        }

        if (apkName == null || apkUrl == null) return null

        return GithubReleaseInfo(
            tagName = tagName,
            title = title,
            body = body,
            publishedAtMillis = publishedMillis,
            htmlUrl = htmlUrl,
            apkAssetName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            buildNumber = extractBuildNumber(tagName, title)
        )
    }

    fun isUpdateAvailable(
        release: GithubReleaseInfo,
        appLastUpdateTimeMillis: Long,
        installedTag: String?,
        skippedTag: String?,
        ignoreSkipped: Boolean
    ): Boolean {
        if (!installedTag.isNullOrBlank() && release.tagName == installedTag) {
            return false
        }
        if (!ignoreSkipped && !skippedTag.isNullOrBlank() && release.tagName == skippedTag) {
            return false
        }

        val installedBuild = installedTag?.let { extractBuildNumber(it) }
        val releaseBuild = release.buildNumber
        if (installedBuild != null && releaseBuild != null) {
            return releaseBuild > installedBuild
        }

        // Fallback for initial baseline (no stored installedTag yet) or non-numeric tags:
        // compare release publish timestamp against the installed APK's install/update time.
        return if (appLastUpdateTimeMillis > 0L && release.publishedAtMillis > 0L) {
            release.publishedAtMillis > appLastUpdateTimeMillis + 60_000L
        } else {
            true
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.getDefault(), "%.1f MB", mb)
        } else {
            String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }
}

class GithubUpdateRepository(private val context: Context) {

    private val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }

    fun cleanupCachedApks(keepPath: String? = null) {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) return
        dir.listFiles()?.forEach { file ->
            if (keepPath == null || file.absolutePath != keepPath) {
                runCatching { file.delete() }
            }
        }
    }

    fun getAppLastUpdateTimeMillis(): Long {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.lastUpdateTime
        }.getOrDefault(0L)
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createInstallIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun fetchLatestRelease(repoSlug: String): Result<GithubReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val slug = GithubUpdateHelper.normalizeRepoSlug(repoSlug)
                ?: throw IllegalArgumentException("Enter a valid GitHub repository (owner/repo).")
            val apiUrl = URL("https://api.github.com/repos/$slug/releases/latest")
            val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "QorePulse-Android")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                when (code) {
                    200 -> {
                        GithubUpdateHelper.parseReleaseJson(body)
                            ?: throw IOException("Latest release on $slug has no downloadable .apk asset yet.")
                    }
                    404 -> throw IOException("No published GitHub Release found for $slug.")
                    403 -> throw IOException("GitHub API rate limit reached. Try again in a few minutes.")
                    else -> throw IOException("GitHub returned HTTP $code while checking for updates.")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadApk(
        release: GithubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            cleanupCachedApks()
            val safeFileName = release.apkAssetName
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
            val targetFile = File(updatesDir, safeFileName)
            val partFile = File(updatesDir, "$safeFileName.part")
            if (partFile.exists()) partFile.delete()
            if (targetFile.exists()) targetFile.delete()

            val conn = openFollowingRedirects(release.apkDownloadUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IOException("Failed to download APK (HTTP $code).")
                }
                val headerLen = conn.contentLengthLong
                val totalBytes = if (headerLen > 0L) headerLen else release.apkSizeBytes

                var downloaded = 0L
                var lastNotifiedBytes = 0L
                onProgress(0L, totalBytes)

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastNotifiedBytes >= 64 * 1024) {
                                lastNotifiedBytes = downloaded
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(downloaded, totalBytes.coerceAtLeast(downloaded))

                if (!partFile.exists() || partFile.length() <= 0L) {
                    throw IOException("Downloaded APK file is empty.")
                }
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                targetFile
            } catch (t: Throwable) {
                runCatching { partFile.delete() }
                throw t
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openFollowingRedirects(startUrl: String, maxHops: Int = 5): HttpURLConnection {
        var currentUrl = URL(startUrl)
        repeat(maxHops + 1) {
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "QorePulse-Android")
                setRequestProperty("Accept", "application/octet-stream")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect response missing Location header.")
                }
                currentUrl = URL(currentUrl, location)
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects while downloading APK.")
    }
}
