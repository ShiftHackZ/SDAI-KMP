package com.shifthackz.aisdv1.presentation.gallery.detail

import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.presentation.components.image.ImageSaveResult
import com.shifthackz.aisdv1.presentation.components.image.ImageSaver
import com.shifthackz.aisdv1.presentation.components.utils.OriginalImageFileExporter
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Verifies gallery actions at the Android clipboard, share chooser and media-save boundaries.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class AndroidGalleryDetailPlatformActionsTest {
    @get:Rule
    val files = TemporaryFolder()

    private val application = RuntimeEnvironment.getApplication()
    private val imageSaver = mockk<ImageSaver>()
    private val originals = mockk<OriginalImageFileExporter>()
    private val details = "Watercolor shoreline\nSteps: 20"

    @Test
    fun `given a gallery detail shows generation parameters, the user copies them, expected exact plain text on Android clipboard`() =
        runTest {
            // Given
            val actions = actions()

            // When
            val outcome = actions.copyText(details)

            // Then
            val clipboard =
                application.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = checkNotNull(clipboard.primaryClip)
            assertEquals(GalleryDetailActionResult.Done, outcome)
            assertEquals("SDAI gallery detail", clip.description.label)
            assertEquals(details, clip.getItemAt(0).text)
        }

    @Test
    fun `given a gallery detail has a prompt to share, the user opens Android sharing, expected text chooser content unchanged`() =
        runTest {
            // Given
            val actions = actions()

            // When
            val outcome = actions.shareText(details)

            // Then
            val chooser = shadowOf(application).nextStartedActivity

            @Suppress("DEPRECATION")
            val target = checkNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
            assertEquals(GalleryDetailActionResult.Done, outcome)
            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            assertEquals(Intent.ACTION_SEND, target.action)
            assertEquals("text/plain", target.type)
            assertEquals(details, target.getStringExtra(Intent.EXTRA_TEXT))
        }

    @Test
    fun `given a gallery detail asks Android to open a chooser, activity launch fails without details, expected fallback error feedback`() =
        runTest {
            // Given
            val context = object : ContextWrapper(application) {
                override fun startActivity(intent: Intent) = throw IllegalStateException()
            }
            val actions = actions(context)

            // When
            val outcome = actions.shareText(details)

            // Then
            assertEquals(GalleryDetailActionResult.Failed("Unable to complete action"), outcome)
        }

    @Test
    fun `given the Android saver has three possible outcomes, gallery saves the same original, expected success unsupported and detailed error reflected`() =
        runTest {
            // Given
            val original = "aW1hZ2U="
            coEvery { imageSaver.save(original) } returnsMany listOf(
                ImageSaveResult.Saved,
                ImageSaveResult.Unsupported,
                ImageSaveResult.Failed("Media store unavailable"),
            )
            val actions = actions()

            // When
            val outcomes = List(3) { actions.saveImage(original) }

            // Then
            assertEquals(
                listOf(
                    GalleryDetailActionResult.Done,
                    GalleryDetailActionResult.Unsupported,
                    GalleryDetailActionResult.Failed("Media store unavailable"),
                ),
                outcomes,
            )
            coVerify(exactly = 3) { imageSaver.save(original) }
        }

    @Test
    fun `given an original image was staged for sharing, Android cannot resolve the file provider, expected failure and the staged artifact removed`() =
        runTest {
            // Given
            val staged = files.newFile("original.png")
            val original = "aW1hZ2U="
            coEvery { originals.export(original, any()) } returns staged
            val actions = actions()

            // When
            val outcome = actions.shareImage(original)

            // Then
            assertTrue(outcome is GalleryDetailActionResult.Failed)
            assertFalse(staged.exists())
            coVerify(exactly = 1) { originals.export(original, any()) }
        }

    @Test
    fun `given image staging is canceled by the gallery owner, share exits, expected cancellation instead of failure feedback`() =
        runTest {
            // Given
            val original = "aW1hZ2U="
            val cancellation = CancellationException("Share canceled")
            coEvery { originals.export(original, any()) } throws cancellation
            val actions = actions()

            // When
            val failure = runCatching { actions.shareImage(original) }.exceptionOrNull()

            // Then
            assertTrue(failure is CancellationException)
            assertEquals(cancellation.message, failure?.message)
        }

    /**
     * Creates production gallery actions while controlling dispatch and platform launch behavior.
     *
     * @param context Context used for clipboard and chooser actions.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.actions(context: Context = application): AndroidGalleryDetailPlatformActions {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = mockk<DispatchersProvider> {
            every { io } returns dispatcher
            every { immediate } returns dispatcher
        }
        return AndroidGalleryDetailPlatformActions(
            context = context,
            fileProviderDescriptor = mockk<FileProviderDescriptor> {
                every { providerPath } returns "gallery.test.fileprovider"
            },
            dispatchersProvider = dispatchers,
            originals = originals,
            imageSaver = imageSaver,
        )
    }
}
