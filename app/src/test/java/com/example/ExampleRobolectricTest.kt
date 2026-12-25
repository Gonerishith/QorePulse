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
}
