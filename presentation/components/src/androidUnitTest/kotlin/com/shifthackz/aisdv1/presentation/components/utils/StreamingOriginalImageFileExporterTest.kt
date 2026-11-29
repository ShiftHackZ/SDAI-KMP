package com.shifthackz.aisdv1.presentation.components.utils

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import com.shifthackz.aisdv1.core.common.file.FileProviderDescriptor
import com.shifthackz.aisdv1.presentation.components.widget.image.GalleryMemoryBudget
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Checks byte-preserving exports, input admission, and rollback through the Android image exporter.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StreamingOriginalImageFileExporterTest {
    @get:Rule
    val files = TemporaryFolder()

    @Test
    fun `given a large gallery PNG in a data URI, the image is exported, expected every original byte copied into the PNG file`() =
        runTest {
            // Given
            val bytes = encodedImage(Bitmap.CompressFormat.PNG, edge = 96)
            val encoded = "data:image/png;base64," + Base64.encodeToString(bytes, Base64.DEFAULT)
            val subject = exporter()
            assertTrue(bytes.size > 16_384)

            // When
            val saved = subject.export(encoded, "gallery-image_42")

            // Then
            assertEquals("gallery-image_42.png", saved.name)
            assertEquals(files.root.canonicalFile, saved.parentFile?.canonicalFile)
            assertArrayEquals(bytes, saved.readBytes())
        }

    @Test
    fun `given a gallery JPEG with plain Base64, the image is exported, expected JPEG extension and unchanged bytes`() =
        runTest {
            // Given
            val bytes = encodedImage(Bitmap.CompressFormat.JPEG)
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val subject = exporter()

            // When
            val saved = subject.export(encoded, "original")

            // Then
            assertEquals("original.jpg", saved.name)
            assertArrayEquals(bytes, saved.readBytes())
        }

    @Suppress("DEPRECATION")
    @Test
    fun `given a WebP original with misleading data URI type, export reads the source bytes, expected WebP extension and unchanged bytes`() =
        runTest {
            // Given
            val bytes = encodedImage(Bitmap.CompressFormat.WEBP)
            val encoded = "data:image/png;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            val subject = exporter()

            // When
            val saved = subject.export(encoded, "original")

            // Then
            assertEquals("original.webp", saved.name)
            assertArrayEquals(bytes, saved.readBytes())
        }

    @Test
    fun `given an encoded original exceeds the export budget, export is attempted, expected immediate rejection without a cache file`() =
        runTest {
            // Given
            val bytes = encodedImage(Bitmap.CompressFormat.PNG)
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val subject = exporter(maxEncodedChars = encoded.length - 1)

            // When
            val result = runCatching { subject.export(encoded, "oversized") }

            // Then
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertTrue(files.root.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun `given an unsupported byte signature, a Base64 payload is exported, expected no image file created`() =
        runTest {
            // Given
            val encoded = Base64.encodeToString("GIF89a".encodeToByteArray(), Base64.NO_WRAP)
            val subject = exporter()

            // When
            val result = runCatching { subject.export(encoded, "unsupported") }

            // Then
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertTrue(files.root.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun `given a valid gallery original, a path is passed as its file stem, expected rejection before writing output`() =
        runTest {
            // Given
            val bytes = encodedImage(Bitmap.CompressFormat.PNG)
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val subject = exporter()

            // When
            val result = runCatching { subject.export(encoded, "nested/original") }

            // Then
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(files.root.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun `given an Android export loses its caller while decoding, cancellation is observed during writing, expected partial output removed`() =
        runTest {
            // Given
            val bytes = encodedImage(Bitmap.CompressFormat.PNG, edge = 64)
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val subject = exporter()
            var failure: Throwable? = null
            var savedPath: String? = null

            // When
            launch {
                checkNotNull(currentCoroutineContext()[Job]).cancel()
                runCatching { subject.export(encoded, "cancelled") }
                    .onSuccess { savedPath = it.path }
                    .onFailure { failure = it }
            }.join()

            // Then
            assertNull(savedPath)
            assertTrue(failure is CancellationException)
            assertTrue(files.root.listFiles().orEmpty().isEmpty())
        }

    /**
     * Creates the production streaming exporter with the scenario's private cache and byte budget.
     *
     * @param maxEncodedChars Largest accepted source including a data URI prefix if supplied.
     * @author Dmitriy Moroz
     */
    private fun exporter(maxEncodedChars: Int = 64 * 1024): StreamingOriginalImageFileExporter {
        val descriptor = mockk<FileProviderDescriptor> {
            every { imagesCacheDirPath } returns files.root.absolutePath
        }
        val budget = GalleryMemoryBudget(
            cacheEntries = 2,
            cacheBytes = 128 * 1024L,
            concurrentDecodes = 1,
            encodedChars = maxEncodedChars,
            maxDisplayEdge = 128,
            detailEntries = 3,
            detailMetadataBytes = 1024L,
            metadataWindow = 10,
            metadataPrefetch = 2,
        )
        return StreamingOriginalImageFileExporter(descriptor, budget)
    }

    /**
     * Encodes real Android bitmap data with repeatable varied pixels to exercise chunked reads.
     *
     * @param format Android codec used to produce the original bytes.
     * @param edge Width and height in pixels.
     * @author Dmitriy Moroz
     */
    private fun encodedImage(format: Bitmap.CompressFormat, edge: Int = 8): ByteArray {
        val random = Random(42)
        val pixels = IntArray(edge * edge) {
            Color.rgb(
                random.nextInt(256),
                random.nextInt(256),
                random.nextInt(256)
            )
        }
        val bitmap = Bitmap.createBitmap(pixels, edge, edge, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().use { output ->
                check(bitmap.compress(format, 95, output))
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
