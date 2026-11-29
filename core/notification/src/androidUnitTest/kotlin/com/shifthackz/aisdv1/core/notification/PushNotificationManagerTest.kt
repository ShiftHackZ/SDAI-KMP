package com.shifthackz.aisdv1.core.notification

import android.Manifest
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import com.shifthackz.aisdv1.core.model.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Checks notification policy through Android's notification and process services.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PushNotificationManagerTest {
    private val application = RuntimeEnvironment.getApplication()
    private val service = application.getSystemService(NotificationManager::class.java)
    private val manager: PushNotificationManager = PushNotificationManagerImpl(
        application,
        NotificationManagerCompat.from(application),
    )

    @Test
    fun `given a first notification, channels are created, expected separate alert and silent progress settings`() {
        // Given
        val notification = manager.createNotification("Generation complete", null)

        // When
        manager.show(10, notification)

        // Then
        val alert = service.getNotificationChannel(notification.channelId)
        val progress = service.getNotificationChannel(
            manager.createProgressNotification(
                "Generating",
                null
            ).channelId
        )
        assertEquals(NotificationManager.IMPORTANCE_HIGH, alert.importance)
        assertEquals(NotificationManager.IMPORTANCE_LOW, progress.importance)
        assertNull(progress.sound)
        assertFalse(progress.shouldVibrate())
        assertEquals(10, service.activeNotifications.single().id)
    }

    @Test
    fun `given an existing alert channel, channel creation is requested again, expected user channel retained`() {
        // Given
        val channelId = manager.createNotification("Generation complete", null).channelId
        service.createNotificationChannel(
            NotificationChannel(channelId, "Existing alerts", NotificationManager.IMPORTANCE_LOW)
        )

        // When
        manager.createNotificationChannel()
        manager.createNotificationChannel()

        // Then
        assertEquals(2, service.notificationChannels.size)
        assertEquals("Existing alerts", service.getNotificationChannel(channelId).name.toString())
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            service.getNotificationChannel(channelId).importance
        )
    }

    @Test
    fun `given a progress update, the notification is built, expected progress title body and icon conveyed to Android`() {
        // Given
        val title = "Generating image"
        val body = "12 of 20 steps"

        // When
        val notification =
            manager.createProgressNotification(title, body) { setProgress(20, 12, false) }

        // Then
        assertEquals(
            title,
            notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        )
        assertEquals(body, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals(12, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(20, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertEquals(R.drawable.ic_notification, notification.smallIcon.resId)
    }

    @Test
    fun `given a resource title and optional body, alert notification is built, expected resolved title and no body text`() {
        // Given
        val title = UiText.Resource(android.R.string.ok)

        // When
        val notification = manager.createNotification(title, null)

        // Then
        assertEquals(
            application.getString(android.R.string.ok),
            notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        )
        assertNull(notification.extras.getCharSequence(Notification.EXTRA_TEXT))
    }

    @Test
    fun `given SDAI is foregrounded, instant notification requested, expected no duplicate system alert`() {
        // Given
        val activityManager = application.getSystemService(ActivityManager::class.java)
        val process = RunningAppProcessInfo().apply {
            uid = application.applicationInfo.uid
            importance = RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
        shadowOf(activityManager).setProcesses(listOf(process))

        // When
        manager.createAndShowInstant("Generation complete", "The image is ready")

        // Then
        assertTrue(service.activeNotifications.isEmpty())
    }

    @Test
    @Config(sdk = [33])
    fun `given SDAI is backgrounded, permission is denied and then granted, expected only the permitted notification shown`() {
        // Given
        val activityManager = application.getSystemService(ActivityManager::class.java)
        shadowOf(activityManager).setProcesses(emptyList())
        val applicationShadow = shadowOf(application)
        applicationShadow.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // When
        manager.createAndShowInstant("Hidden alert", "Permission missing")
        assertTrue(service.activeNotifications.isEmpty())
        applicationShadow.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.createAndShowInstant("Generation complete", "The image is ready")

        // Then
        val notification = service.activeNotifications.single().notification
        assertEquals(
            "Generation complete",
            notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        )
        assertEquals(
            "The image is ready",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        )
    }
}
