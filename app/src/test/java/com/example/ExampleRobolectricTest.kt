package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.update.GithubUpdateHelper
import com.example.data.update.GithubUpdateRepository
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `parse GitHub release JSON and create FileProvider install intent`() {
    val json = """
      {
        "tag_name": "debug-apk-build-12-1",
        "name": "Debug APK Build #12",
        "body": "Automatically built debug APK.",
        "draft": false,
        "published_at": "2026-12-25T10:15:30Z",
        "html_url": "https://github.com/rishi/QorePulse/releases/tag/debug-apk-build-12-1",
        "assets": [
          {
            "name": "checksums.txt",
            "size": 128,
            "browser_download_url": "https://github.com/rishi/QorePulse/releases/download/debug-apk-build-12-1/checksums.txt"
          },
          {
            "name": "QorePulse-debug-build-12.apk",
            "size": 15728640,
            "browser_download_url": "https://github.com/rishi/QorePulse/releases/download/debug-apk-build-12-1/QorePulse-debug-build-12.apk"
          }
        ]
      }
    """.trimIndent()

    val release = GithubUpdateHelper.parseReleaseJson(json)
    assertNotNull(release)
    assertEquals("debug-apk-build-12-1", release!!.tagName)
    assertEquals("Debug APK Build #12", release.title)
    assertEquals(12, release.buildNumber)
    assertEquals("QorePulse-debug-build-12.apk", release.apkAssetName)
    assertEquals(15728640L, release.apkSizeBytes)

    // Draft release is ignored
    assertNull(GithubUpdateHelper.parseReleaseJson("""{"tag_name":"t1","draft":true,"assets":[]}"""))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
    val fakeApk = File(updatesDir, "test-update.apk").apply { writeText("apk") }

    val repo = GithubUpdateRepository(context)
    val installIntent = repo.createInstallIntent(fakeApk)
    assertEquals(Intent.ACTION_VIEW, installIntent.action)
    assertEquals("application/vnd.android.package-archive", installIntent.type)
    assertTrue((installIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    assertTrue(installIntent.data.toString().contains(".fileprovider"))
    fakeApk.delete()
  }

  @Test
  fun `parse OTA latest json manifest validates HTTPS, SHA-256, and versionCode`() {
    val validSha = "a".repeat(64)
    val manifestJson = """
      {
        "versionCode": 2,
        "versionName": "1.1.0",
        "tagName": "v1.1.0",
        "downloadUrl": "https://github.com/Gonerishith/QorePulse/releases/download/v1.1.0/QorePulse-v1.1.0-b2.apk",
        "sha256": "$validSha",
        "releaseNotes": "Bug fixes and improvements",
        "mandatory": false
      }
    """.trimIndent()

    val parsed = GithubUpdateHelper.parseManifestJson(manifestJson, "Gonerishith/QorePulse")
    assertNotNull(parsed)
    assertEquals(2, parsed!!.versionCode)
    assertEquals("1.1.0", parsed.versionName)
    assertEquals("v1.1.0", parsed.tagName)
    assertEquals(validSha, parsed.sha256)
    assertEquals("QorePulse v1.1.0", parsed.title)
    assertEquals("manifest", parsed.sourceKind)
    assertEquals(false, parsed.mandatory)

    // Reject insecure HTTP URL
    val httpManifest = manifestJson.replace("https://", "http://")
    assertNull(GithubUpdateHelper.parseManifestJson(httpManifest, "Gonerishith/QorePulse"))

    // Reject missing or malformed SHA-256
    val badShaManifest = manifestJson.replace(validSha, "not-a-valid-hash")
    assertNull(GithubUpdateHelper.parseManifestJson(badShaManifest, "Gonerishith/QorePulse"))

    // Strict monotonic versionCode check: never downgrade or reinstall same version
    assertTrue(
      GithubUpdateHelper.isUpdateAvailable(
        release = parsed,
        appLastUpdateTimeMillis = 0L,
        installedTag = null,
        skippedTag = null,
        ignoreSkipped = false,
        installedVersionCode = 1
      )
    )
    assertEquals(
      false,
      GithubUpdateHelper.isUpdateAvailable(
        release = parsed,
        appLastUpdateTimeMillis = 0L,
        installedTag = null,
        skippedTag = null,
        ignoreSkipped = true,
        installedVersionCode = 2
      )
    )
    assertEquals(
      false,
      GithubUpdateHelper.isUpdateAvailable(
        release = parsed,
        appLastUpdateTimeMillis = 0L,
        installedTag = null,
        skippedTag = null,
        ignoreSkipped = true,
        installedVersionCode = 5
      )
    )

    // Mandatory updates ignore skipped tag
    val mandatory = parsed.copy(mandatory = true)
    assertTrue(
      GithubUpdateHelper.isUpdateAvailable(
        release = mandatory,
        appLastUpdateTimeMillis = 0L,
        installedTag = null,
        skippedTag = mandatory.tagName,
        ignoreSkipped = false,
        installedVersionCode = 1
      )
    )
  }

  @Test
  fun `verifyDownloadedApk rejects mismatched SHA-256 and deletes file`() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GithubUpdateRepository(context)
    val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
    val apkFile = File(updatesDir, "tampered.apk").apply { writeText("corrupted payload") }

    val actualSha = GithubUpdateHelper.computeSha256Hex(apkFile)
    assertTrue(GithubUpdateHelper.verifySha256(actualSha, actualSha.uppercase()))
    assertEquals(false, GithubUpdateHelper.verifySha256(actualSha, "0".repeat(64)))

    val result = repo.verifyDownloadedApk(
      apkFile = apkFile,
      expectedSha256 = "0".repeat(64),
      expectedMinVersionCode = 2
    )
    assertTrue(result is com.example.data.update.ApkVerificationResult.Invalid)
    assertEquals(false, apkFile.exists())

    val msg = com.example.data.update.UpdateInstallReceiver.mapInstallFailureMessage(
      android.content.pm.PackageInstaller.STATUS_FAILURE_CONFLICT,
      null
    )
    assertTrue(msg.contains("signature") || msg.contains("version"))
  }
}
