package com.shifthackz.aisdv1.presentation.components.image

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.gateway.MediaStoreGateway
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/**
 * Verifies original image export and failure reporting at the Android media-store boundary.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidImageSaverTest {
    private val media = mockk<MediaStoreGateway>()

    @Test
    fun `given a gallery image has a data URL header, it is saved, expected the original encoded image bytes and a generated file name`() =
        runTest {
            // Given
            val image = png()
            val name = slot<String>()
            val content = slot<ByteArray>()
            every { media.exportToFile(capture(name), capture(content)) } just runs
            val original = "data:image/png;base64,${Base64.encodeToString(image, Base64.NO_WRAP)}"

            // When
            val result = saver().save(original)

            // Then
            assertEquals(ImageSaveResult.Saved, result)
            assertArrayEquals(image, content.captured)
            assertTrue(name.captured.matches(Regex("sdai_\\d+")))
            verify(exactly = 1) { media.exportToFile(any(), any()) }
        }

    @Test
    fun `given a gallery image payload is invalid base64, save is requested, expected decoding failure before the storage write`() =
        runTest {
            // Given
            val invalid = "data:image/png;base64,invalid-base64:"

            // When
            val result = saver().save(invalid)

            // Then
            assertTrue(result is ImageSaveResult.Failed)
            verify(exactly = 0) { media.exportToFile(any(), any()) }
        }

    @Test
    fun `given Android rejects a media-store write, save completes, expected an explicit failure preserving the explanation`() =
        runTest {
            // Given
            val image = Base64.encodeToString(png(), Base64.NO_WRAP)
            every {
                media.exportToFile(
                    any(),
                    any()
                )
            } throws IllegalStateException("Media storage is read only")

            // When
            val result = saver().save(image)

            // Then
            assertEquals(ImageSaveResult.Failed("Media storage is read only"), result)
        }

    @Test
    fun `given Android rejects an export without supplying a reason, save completes, expected the adapter fallback failure`() =
        runTest {
            // Given
            val image = Base64.encodeToString(png(), Base64.NO_WRAP)
            every { media.exportToFile(any(), any()) } throws IllegalStateException()

            // When
            val result = saver().save(image)

            // Then
            assertEquals(ImageSaveResult.Failed("Unable to save image"), result)
        }

    @Test
    fun `given original image export is in progress, the write is canceled, expected cancellation propagated to its owner`() =
        runTest {
            // Given
            val image = Base64.encodeToString(png(), Base64.NO_WRAP)
            val cancellation = CancellationException("Export canceled")
            every { media.exportToFile(any(), any()) } throws cancellation

            // When
            val failure = runCatching { saver().save(image) }.exceptionOrNull()

            // Then
            assertTrue(failure is CancellationException)
            assertEquals(cancellation.message, failure?.message)
        }

    /**
     * Uses the production save adapter with a scheduler shared by the test scope.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.saver(): AndroidImageSaver {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = mockk<DispatchersProvider> { every { io } returns dispatcher }
        return AndroidImageSaver(media, dispatchers)
    }

    /**
     * Encodes repeatable test pixels through the same PNG codec used by gallery images.
     *
     * @author Dmitriy Moroz
     */
    private fun png(): ByteArray {
        val bitmap = Bitmap.createBitmap(16, 8, Bitmap.Config.ARGB_8888)
        return try {
            bitmap.eraseColor(Color.RED)
            ByteArrayOutputStream().use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                stream.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
