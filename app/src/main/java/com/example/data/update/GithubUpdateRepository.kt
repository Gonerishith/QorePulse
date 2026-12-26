package com.example.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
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
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.util.Locale

const val DEFAULT_UPDATES_REPO_SLUG = "Gonerishith/QorePulse-Updates"
const val AUTO_UPDATE_INTERVAL_MILLIS = 6L * 60L * 60L * 1000L // 6 hours

data class GithubReleaseInfo(
    val tagName: String,
    val title: String,
    val body: String,
    val publishedAtMillis: Long,
    val htmlUrl: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val buildNumber: Int?,
    val versionCode: Int? = null,
    val versionName: String? = null,
    val sha256: String? = null,
    val mandatory: Boolean = false,
    val sourceKind: String = "release_api"
)

sealed class ApkVerificationResult {
    data class Valid(
        val versionCode: Long,
        val versionName: String?,
        val sha256Hex: String,
        val signingCertSha256Hex: String
    ) : ApkVerificationResult()

    data class Invalid(val reason: String) : ApkVerificationResult()
}

enum class UpdateStage {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    INSTALLING,
    INSTALLED,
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
    val verificationNote: String? = null,
    val repoSlug: String = DEFAULT_UPDATES_REPO_SLUG,
    val installedVersionCode: Int = 0,
    val installedVersionName: String = ""
)

object GithubUpdateHelper {

    private val slugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val sha256Regex = Regex("^[0-9a-fA-F]{64}$")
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

    fun isHttpsUrl(rawUrl: String): Boolean {
        return runCatching {
            val url = URL(rawUrl.trim())
            url.protocol.equals("https", ignoreCase = true) && !url.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun isValidSha256(hex: String?): Boolean {
        return !hex.isNullOrBlank() && sha256Regex.matches(hex.trim())
    }

    fun extractBuildNumber(tagName: String, title: String = ""): Int? {
        ciTagRegex.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        ciTitleRegex.find(title)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return null
    }

    /**
     * Parses a production OTA `latest.json` manifest:
     * {
     *   "versionCode": 2,
     *   "versionName": "1.0.1",
     *   "downloadUrl": "https://...",
     *   "sha256": "<64-char hex>",
     *   "releaseNotes": "...",
     *   "mandatory": false
     * }
     */
    fun parseManifestJson(json: String, repoSlug: String): GithubReleaseInfo? {
        if (json.isBlank()) return null
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return null

        val versionCode = obj.optInt("versionCode", -1)
        if (versionCode < 1) return null

        val versionName = obj.optString("versionName").trim()
        if (versionName.isEmpty()) return null

        val downloadUrl = obj.optString("downloadUrl").trim()
        if (!isHttpsUrl(downloadUrl)) return null

        val sha256 = obj.optString("sha256").trim().lowercase(Locale.US)
        if (!isValidSha256(sha256)) return null

        val releaseNotes = obj.optString("releaseNotes").trim()
        val mandatory = obj.optBoolean("mandatory", false)
        val sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L)
        val publishedMillis = runCatching {
            val raw = obj.optString("publishedAt").trim()
            if (raw.isNotEmpty()) Instant.parse(raw).toEpochMilli() else 0L
        }.getOrDefault(0L)

        val assetName = runCatching {
            URL(downloadUrl).path.substringAfterLast('/').ifBlank { "QorePulse-v$versionName.apk" }
        }.getOrDefault("QorePulse-v$versionName.apk")

        val tagName = obj.optString("tagName").trim().ifEmpty { "v$versionName" }

        return GithubReleaseInfo(
            tagName = tagName,
            title = "QorePulse v$versionName",
            body = releaseNotes,
            publishedAtMillis = publishedMillis,
            htmlUrl = "https://github.com/$repoSlug/releases/latest",
            apkAssetName = assetName,
            apkDownloadUrl = downloadUrl,
            apkSizeBytes = sizeBytes,
            buildNumber = versionCode,
            versionCode = versionCode,
            versionName = versionName,
            sha256 = sha256,
            mandatory = mandatory,
            sourceKind = "manifest"
        )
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
            if (name.endsWith(".apk", ignoreCase = true) && isHttpsUrl(url)) {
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
            buildNumber = extractBuildNumber(tagName, title),
            sourceKind = "release_api"
        )
    }

    fun isUpdateAvailable(
        release: GithubReleaseInfo,
        appLastUpdateTimeMillis: Long,
        installedTag: String?,
        skippedTag: String?,
        ignoreSkipped: Boolean,
        installedVersionCode: Int = 0
    ): Boolean {
        // Production manifest path: strict monotonic versionCode check (never downgrade)
        val manifestVersionCode = release.versionCode
        if (manifestVersionCode != null && installedVersionCode > 0) {
            if (manifestVersionCode <= installedVersionCode) {
                return false
            }
            if (!ignoreSkipped && !release.mandatory && !skippedTag.isNullOrBlank() && release.tagName == skippedTag) {
                return false
            }
            return true
        }

        if (!installedTag.isNullOrBlank() && release.tagName == installedTag) {
            return false
        }
        if (!ignoreSkipped && !release.mandatory && !skippedTag.isNullOrBlank() && release.tagName == skippedTag) {
            return false
        }

        val installedBuild = installedTag?.let { extractBuildNumber(it) }
        val releaseBuild = release.buildNumber
        if (installedBuild != null && releaseBuild != null) {
            return releaseBuild > installedBuild
        }

        // Fallback for initial baseline (no stored installedTag yet) or non-numeric tags
        return if (appLastUpdateTimeMillis > 0L && release.publishedAtMillis > 0L) {
            release.publishedAtMillis > appLastUpdateTimeMillis + 60_000L
        } else {
            true
        }
    }

    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifySha256(actualHex: String, expectedHex: String?): Boolean {
        if (!isValidSha256(actualHex) || !isValidSha256(expectedHex)) return false
        val a = actualHex.trim().lowercase(Locale.US).toByteArray(Charsets.US_ASCII)
        val b = expectedHex!!.trim().lowercase(Locale.US).toByteArray(Charsets.US_ASCII)
        return MessageDigest.isEqual(a, b)
    }

    fun sha256OfBytes(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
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

    private fun getInstalledPackageInfo(flags: Int = 0): PackageInfo? {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull()
    }

    fun getInstalledVersionCode(): Int {
        val info = getInstalledPackageInfo() ?: return 0
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
    }

    fun getInstalledVersionName(): String {
        return getInstalledPackageInfo()?.versionName.orEmpty().ifBlank { "1.0" }
    }

    fun getAppLastUpdateTimeMillis(): Long {
        return getInstalledPackageInfo()?.lastUpdateTime ?: 0L
    }

    private fun extractSigningCertDigests(info: PackageInfo): Set<String> {
        val rawBytesList = mutableListOf<ByteArray>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners?.forEach { rawBytesList.add(it.toByteArray()) }
                } else {
                    signingInfo.signingCertificateHistory?.forEach { rawBytesList.add(it.toByteArray()) }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.forEach { rawBytesList.add(it.toByteArray()) }
        }
        return rawBytesList.map { GithubUpdateHelper.sha256OfBytes(it) }.toSet()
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

    /**
     * FileProvider-backed installation intent (fallback if PackageInstaller session fails).
     */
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

    /**
     * Streams the verified APK into an Android [PackageInstaller] session and commits it with
     * an explicit PendingIntent to [UpdateInstallReceiver]. Always requires user confirmation.
     */
    suspend fun commitPackageInstallerSession(apkFile: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
            }
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            try {
                FileInputStream(apkFile).use { input ->
                    session.openWrite("qorepulse_update.apk", 0, apkFile.length()).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                        session.fsync(output)
                    }
                }
                val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                    action = UpdateInstallReceiver.ACTION_INSTALL_STATUS
                    setPackage(context.packageName)
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                session.commit(pendingIntent.intentSender)
                sessionId
            } catch (t: Throwable) {
                runCatching { session.abandon() }
                throw t
            } finally {
                session.close()
            }
        }
    }

    /**
     * Verifies SHA-256 checksum, package name, monotonic versionCode, and signing certificate
     * consistency against the currently installed QorePulse package.
     */
    suspend fun verifyDownloadedApk(
        apkFile: File,
        expectedSha256: String?,
        expectedMinVersionCode: Int?
    ): ApkVerificationResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return@withContext ApkVerificationResult.Invalid("Downloaded APK file is empty or missing.")
        }

        val actualSha = runCatching { GithubUpdateHelper.computeSha256Hex(apkFile) }.getOrNull()
            ?: return@withContext ApkVerificationResult.Invalid("Could not calculate APK SHA-256 checksum.")

        if (expectedSha256 != null) {
            if (!GithubUpdateHelper.verifySha256(actualSha, expectedSha256)) {
                runCatching { apkFile.delete() }
                return@withContext ApkVerificationResult.Invalid(
                    "Security check failed: downloaded APK checksum does not match the release manifest."
                )
            }
        }

        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        val pm = context.packageManager
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(sigFlag.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, sigFlag)
            }
        }.getOrNull()

        if (archiveInfo == null) {
            runCatching { apkFile.delete() }
            return@withContext ApkVerificationResult.Invalid("Downloaded file is not a valid Android APK package.")
        }

        if (archiveInfo.packageName != context.packageName) {
            runCatching { apkFile.delete() }
            return@withContext ApkVerificationResult.Invalid(
                "Incompatible update package (${archiveInfo.packageName}). Expected ${context.packageName}."
            )
        }

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        val installedCode = getInstalledVersionCode().toLong()
        if (archiveVersionCode <= installedCode) {
            runCatching { apkFile.delete() }
            return@withContext ApkVerificationResult.Invalid(
                "Update rejected: version code $archiveVersionCode is not newer than installed $installedCode."
            )
        }
        if (expectedMinVersionCode != null && archiveVersionCode < expectedMinVersionCode.toLong()) {
            runCatching { apkFile.delete() }
            return@withContext ApkVerificationResult.Invalid(
                "Downloaded APK version code ($archiveVersionCode) does not match manifest ($expectedMinVersionCode)."
            )
        }

        val installedInfo = getInstalledPackageInfo(sigFlag)
        val installedCerts = installedInfo?.let { extractSigningCertDigests(it) }.orEmpty()
        val archiveCerts = extractSigningCertDigests(archiveInfo)

        if (archiveCerts.isEmpty()) {
            runCatching { apkFile.delete() }
            return@withContext ApkVerificationResult.Invalid("Update APK is missing a valid signing certificate.")
        }
        if (installedCerts.isNotEmpty() && installedCerts.intersect(archiveCerts).isEmpty()) {
            runCatching { apkFile.delete() }
            return@withContext ApkVerificationResult.Invalid(
                "Signing certificate mismatch. Install this signed release cleanly once after matching the permanent release key."
            )
        }

        ApkVerificationResult.Valid(
            versionCode = archiveVersionCode,
            versionName = archiveInfo.versionName,
            sha256Hex = actualSha,
            signingCertSha256Hex = archiveCerts.first()
        )
    }

    /**
     * Fetches the public update manifest (`latest.json`) over HTTPS with zero credentials.
     * Order:
     * 1. Raw GitHub manifest: `https://raw.githubusercontent.com/<slug>/main/latest.json`
     * 2. Latest release asset: `https://github.com/<slug>/releases/latest/download/latest.json`
     * 3. Legacy fallback (custom repos without manifest): GitHub Releases API JSON
     */
    suspend fun fetchLatestRelease(repoSlug: String): Result<GithubReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val slug = GithubUpdateHelper.normalizeRepoSlug(repoSlug)
                ?: throw IllegalArgumentException("Enter a valid GitHub repository (owner/repo).")

            val manifestUrls = listOf(
                "https://raw.githubusercontent.com/$slug/main/latest.json",
                "https://github.com/$slug/releases/latest/download/latest.json"
            )
            var lastManifestError: String? = null
            for (url in manifestUrls) {
                val res = fetchTextOverHttps(url, accept = "application/json")
                if (res.first in 200..299) {
                    val parsed = GithubUpdateHelper.parseManifestJson(res.second, slug)
                    if (parsed != null) return@runCatching parsed
                    lastManifestError = "Update manifest latest.json is invalid or missing SHA-256."
                } else if (res.first == 404) {
                    continue
                } else if (res.first > 0) {
                    lastManifestError = "Update server returned HTTP ${res.first}."
                }
            }

            // Fallback for custom GitHub repos using standard Releases API without latest.json
            val apiUrl = "https://api.github.com/repos/$slug/releases/latest"
            val (code, body) = fetchTextOverHttps(
                apiUrl,
                accept = "application/vnd.github+json",
                extraHeaders = mapOf("X-GitHub-Api-Version" to "2022-11-28")
            )
            when (code) {
                200 -> GithubUpdateHelper.parseReleaseJson(body)
                    ?: throw IOException(lastManifestError ?: "No valid APK release found on $slug.")
                404 -> throw IOException(lastManifestError ?: "No published update manifest or release found for $slug.")
                403 -> throw IOException("GitHub API rate limit reached. Try again in a few minutes.")
                else -> throw IOException(lastManifestError ?: "Unable to check updates (HTTP $code).")
            }
        }
    }

    private fun fetchTextOverHttps(
        startUrl: String,
        accept: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): Pair<Int, String> {
        if (!GithubUpdateHelper.isHttpsUrl(startUrl)) {
            throw IOException("Insecure update URL rejected (HTTPS required).")
        }
        val conn = openFollowingRedirects(startUrl, accept = accept, extraHeaders = extraHeaders)
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        release: GithubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!GithubUpdateHelper.isHttpsUrl(release.apkDownloadUrl)) {
                throw IOException("Update download URL must use HTTPS.")
            }
            cleanupCachedApks()
            val safeFileName = release.apkAssetName
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
            val targetFile = File(updatesDir, safeFileName)
            val partFile = File(updatesDir, "$safeFileName.part")
            if (partFile.exists()) partFile.delete()
            if (targetFile.exists()) targetFile.delete()

            val conn = openFollowingRedirects(release.apkDownloadUrl, accept = "application/octet-stream")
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

    private fun openFollowingRedirects(
        startUrl: String,
        accept: String,
        extraHeaders: Map<String, String> = emptyMap(),
        maxHops: Int = 5
    ): HttpURLConnection {
        var currentUrl = URL(startUrl)
        repeat(maxHops + 1) {
            if (!currentUrl.protocol.equals("https", ignoreCase = true)) {
                throw IOException("Insecure redirect rejected (HTTPS required).")
            }
            val conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                useCaches = false
                setRequestProperty("User-Agent", "QorePulse-Android")
                setRequestProperty("Accept", accept)
                setRequestProperty("Cache-Control", "no-cache")
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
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
        throw IOException("Too many redirects while contacting update server.")
    }
}
