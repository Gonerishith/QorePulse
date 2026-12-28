package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.drawable.VectorDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.notifications.QoreNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class NotificationIconTest {

    @Test
    fun iconResources_pointToMonochromeVectorAndCurrentOfficialLogo() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(R.drawable.ic_stat_qorepulse, QoreNotificationHelper.SMALL_ICON_RES)
        assertEquals(R.drawable.img_app_logo, QoreNotificationHelper.LARGE_ICON_RES)

        val smallDrawable = ContextCompat.getDrawable(context, QoreNotificationHelper.SMALL_ICON_RES)
        assertNotNull("ic_stat_qorepulse must resolve cleanly", smallDrawable)
        assertTrue(
            "Small notification icon should be a scalable VectorDrawable",
            smallDrawable is VectorDrawable
        )
    }

    @Test
    fun allNotifications_useMonochromeSmallIconLargeLogoAndPreserveChannelsAndIds() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = app.getSystemService(NotificationManager::class.java)
        val shadowManager = Shadows.shadowOf(manager)

        QoreNotificationHelper.postSyncSummary(app, recordsSynced = 42, workoutCount = 2)
        QoreNotificationHelper.postStepGoalReached(app, steps = 10_000L, goal = 10_000)
        QoreNotificationHelper.postAiCoachBriefing(
            context = app,
            title = "Morning Brief",
            shortMessage = "Great sleep last night.",
            expandedText = "Great sleep last night. Stay hydrated today."
        )

        val syncNotification = shadowManager.getNotification(2001)
        val goalNotification = shadowManager.getNotification(2002)
        val coachNotification = shadowManager.getNotification(2003)

        assertNotNull(syncNotification)
        assertNotNull(goalNotification)
        assertNotNull(coachNotification)

        // Small icons must all use the dedicated monochrome white vector drawable
        assertEquals(R.drawable.ic_stat_qorepulse, syncNotification.smallIcon.resId)
        assertEquals(R.drawable.ic_stat_qorepulse, goalNotification.smallIcon.resId)
        assertEquals(R.drawable.ic_stat_qorepulse, coachNotification.smallIcon.resId)

        // Channels preserved
        assertEquals(QoreNotificationHelper.CHANNEL_SYNC, syncNotification.channelId)
        assertEquals(QoreNotificationHelper.CHANNEL_GOALS, goalNotification.channelId)
        assertEquals(QoreNotificationHelper.CHANNEL_AI_COACH, coachNotification.channelId)

        // Titles preserved
        assertEquals(
            "QorePulse sync complete",
            syncNotification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
        )
        assertEquals(
            "Daily step goal reached!",
            goalNotification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
        )
        assertEquals(
            "Morning Brief",
            coachNotification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
        )
        assertTrue(
            syncNotification.extras.getCharSequence(android.app.Notification.EXTRA_TEXT)
                ?.toString()
                .orEmpty()
                .contains("Archived 42 entries including 2 workout(s).")
        )
    }

    @Test
    fun icStatQorepulseXml_isPureWhiteTransparentVectorWithNoGreenOrDecorativeColors() {
        val xmlFile = java.io.File("src/main/res/drawable/ic_stat_qorepulse.xml")
        assertTrue("ic_stat_qorepulse.xml must exist", xmlFile.exists())
        val content = xmlFile.readText(Charsets.UTF_8)
        assertTrue(content.contains("android:width=\"24dp\""))
        assertTrue(content.contains("android:height=\"24dp\""))
        assertTrue(content.contains("android:viewportWidth=\"24\""))
        assertTrue(content.contains("android:viewportHeight=\"24\""))
        val fillColors = Regex("""android:fillColor="([^"]+)"""").findAll(content)
            .map { it.groupValues[1].uppercase() }
            .toList()
        assertTrue("Vector must declare fill colors", fillColors.isNotEmpty())
        assertTrue(
            "All fill colors must be pure white (#FFFFFF), found: $fillColors",
            fillColors.all { it == "#FFFFFF" || it == "#FFFFFFFF" }
        )
    }
}
