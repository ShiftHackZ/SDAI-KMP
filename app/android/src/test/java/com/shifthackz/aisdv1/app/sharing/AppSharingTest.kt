package com.shifthackz.aisdv1.app.sharing

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import com.shifthackz.aisdv1.core.sharing.shareEmail
import com.shifthackz.aisdv1.core.sharing.shareFile
import com.shifthackz.aisdv1.core.sharing.shareText
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Verifies chooser intents and grants with the application's real Android file provider paths.
 *
 * @author Dmitriy Moroz
 */
@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class AppSharingTest {
    private val app = RuntimeEnvironment.getApplication()
    private val authority = "${app.packageName}.fileprovider"

    @Before
    fun attachFileProvider() {
        val providerInfo = checkNotNull(
            app.packageManager.resolveContentProvider(
                authority,
                PackageManager.GET_META_DATA
            )
        )
        FileProvider().attachInfo(app, providerInfo)
    }

    @Test
    fun `given a generated prompt is shared from an Activity, chooser opens, expected exact text without a new task`() {
        // Given
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val prompt = "Mountains in morning fog\nSteps: 20"

        // When
        activity.shareText(prompt, "Send generation parameters")

        // Then
        val chooser = shadowOf(activity).nextStartedActivity
        val outgoing = target(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertEquals("Send generation parameters", chooser.getCharSequenceExtra(Intent.EXTRA_TITLE))
        assertEquals(Intent.ACTION_SEND, outgoing.action)
        assertEquals("text/plain", outgoing.type)
        assertEquals(prompt, outgoing.getStringExtra(Intent.EXTRA_TEXT))
        assertFalse(chooser.hasFlag(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @Test
    fun `given a generated file is shared from application context, chooser opens, expected readable app URI and a new task`() {
        // Given
        val exported = cacheFile("images", "original.png")

        // When
        app.shareFile(exported, authority, "image/png", "Share original")

        // Then
        val chooser = shadowOf(app).nextStartedActivity
        val outgoing = target(chooser)
        val uri = checkNotNull(outgoing.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", uri.scheme)
        assertEquals(authority, uri.authority)
        assertEquals(exported.name, uri.lastPathSegment)
        assertEquals("image/png", outgoing.type)
        assertEquals(uri, checkNotNull(outgoing.clipData).getItemAt(0).uri)
        assertTrue(chooser.hasFlag(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertTrue(chooser.hasFlag(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        assertTrue(outgoing.hasFlag(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    @Test
    fun `given a support email is sent without an attachment, chooser opens, expected mail fields without an attachment URI`() {
        // Given
        val address = "support@example.test"

        // When
        app.shareEmail(address, "Generation report", "Model failed to load")

        // Then
        val outgoing = target(shadowOf(app).nextStartedActivity)
        assertEquals(Intent.ACTION_SEND, outgoing.action)
        assertEquals("message/rfc822", outgoing.type)
        assertArrayEquals(arrayOf(address), outgoing.getStringArrayExtra(Intent.EXTRA_EMAIL))
        assertEquals("Generation report", outgoing.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals("Model failed to load", outgoing.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(outgoing.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertNull(outgoing.clipData?.getItemAt(0)?.uri)
    }

    @Test
    fun `given support reporting includes the same attachment twice, the email is opened, expected one URI stream and read grant`() {
        // Given
        val log = cacheFile("logs", "generation.log")

        // When
        app.shareEmail(
            "support@example.test",
            "Generation report",
            file = log,
            fileProviderPath = authority,
            extraFiles = listOf(log)
        )

        // Then
        val outgoing = target(shadowOf(app).nextStartedActivity)
        val attachment = checkNotNull(outgoing.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals(Intent.ACTION_SEND, outgoing.action)
        assertEquals(log.name, attachment.lastPathSegment)
        val shared = checkNotNull(outgoing.clipData)
        assertEquals(1, shared.itemCount)
        assertEquals(attachment, shared.getItemAt(0).uri)
        assertTrue(outgoing.hasFlag(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    @Test
    fun `given support reporting includes a log and an exported image, the email is opened, expected both app URIs in original order`() {
        // Given
        val log = cacheFile("logs", "generation.log")
        val report = cacheFile("images", "reported.png")

        // When
        app.shareEmail(
            "support@example.test",
            "Generation report",
            file = log,
            fileProviderPath = authority,
            extraFiles = listOf(report, log),
        )

        // Then
        val chooser = shadowOf(app).nextStartedActivity
        val outgoing = target(chooser)
        val attachments =
            checkNotNull(outgoing.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals(Intent.ACTION_SEND_MULTIPLE, outgoing.action)
        assertEquals(listOf(log.name, report.name), attachments.map(Uri::getLastPathSegment))
        val shared = checkNotNull(outgoing.clipData)
        assertEquals(2, shared.itemCount)
        assertEquals(attachments, List(2) { shared.getItemAt(it).uri })
        assertTrue(chooser.hasFlag(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    /**
     * Creates an owned share source below a path declared in the production manifest.
     *
     * @param directory App cache subdirectory read by the file provider.
     * @param name File name exposed to a chosen share target.
     * @author Dmitriy Moroz
     */
    private fun cacheFile(directory: String, name: String): File =
        File(
            File(app.cacheDir, directory).apply { mkdirs() },
            name
        ).apply { writeText("share source") }

    /**
     * Reads the application intent wrapped by the Android share chooser.
     *
     * @param chooser Captured chooser activity launch intent.
     * @author Dmitriy Moroz
     */
    private fun target(chooser: Intent): Intent =
        checkNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT))

    /**
     * Checks whether a flag was set on the outgoing activity intent.
     *
     * @param flag Android intent flag expected by the share flow.
     * @author Dmitriy Moroz
     */
    private fun Intent.hasFlag(flag: Int): Boolean = flags and flag != 0
}
