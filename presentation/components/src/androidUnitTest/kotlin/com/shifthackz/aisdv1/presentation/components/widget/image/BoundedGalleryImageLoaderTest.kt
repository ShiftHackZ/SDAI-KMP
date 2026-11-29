package com.shifthackz.aisdv1.presentation.components.widget.image

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.gateway.GalleryReadGateway
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/**
 * Checks revision-aware caching and admission with the production Android sampling decoder.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoundedGalleryImageLoaderTest {
    private val source = mockk<GalleryReadGateway>()
    private val budget = GalleryMemoryBudget(
        cacheEntries = 2,
        cacheBytes = 128 * 1024L,
        concurrentDecodes = 1,
        encodedChars = 4096,
        maxDisplayEdge = 128,
        detailEntries = 3,
        detailMetadataBytes = 1024,
        metadataWindow = 10,
        metadataPrefetch = 2,
    )

    @Test
    fun `given an oversized gallery original, nearby display sizes are requested, expected one sampled bitmap reused within the edge bucket`() =
        runTest {
            // Given
            coEvery { source.image(1, "r1", false, budget.encodedChars) } returns encodedImage(256)
            val loader = loader()

            // When
            val first = loader.load(1, "r1", false, 65)
            val second = loader.load(1, "r1", false, 110)
            val capped = loader.load(1, "r1", false, 1024)

            // Then
            assertEquals(128, checkNotNull(first).width)
            assertEquals(128, first.height)
            assertSame(first, second)
            assertSame(first, capped)
            coVerify(exactly = 1) { source.image(1, "r1", false, budget.encodedChars) }
        }

    @Test
    fun `given a gallery row already has a decoded result, its input and a later revision are requested, expected independent reads and images`() =
        runTest {
            // Given
            val encoded = encodedImage(32)
            coEvery { source.image(1, any(), any(), budget.encodedChars) } returns encoded
            val loader = loader()
            val original = checkNotNull(loader.load(1, "r1", false, 64))

            // When
            val input = checkNotNull(loader.load(1, "r1", true, 64))
            val revised = checkNotNull(loader.load(1, "r2", false, 64))

            // Then
            assertNotSame(original, input)
            assertNotSame(original, revised)
            coVerify(exactly = 1) { source.image(1, "r1", true, budget.encodedChars) }
            coVerify(exactly = 1) { source.image(1, "r2", false, budget.encodedChars) }
        }

    @Test
    fun `given two cached gallery images, a recent entry is reused and a third is loaded, expected only the least recent entry read again`() =
        runTest {
            // Given
            coEvery { source.image(any(), "r1", false, budget.encodedChars) } returns encodedImage(
                32
            )
            val loader = loader()
            val first = checkNotNull(loader.load(1, "r1", false, 64))
            val second = checkNotNull(loader.load(2, "r1", false, 64))

            // When
            loader.load(1, "r1", false, 64)
            loader.load(3, "r1", false, 64)
            val retained = loader.load(1, "r1", false, 64)
            val decodedAgain = checkNotNull(loader.load(2, "r1", false, 64))

            // Then
            assertSame(first, retained)
            assertNotSame(second, decodedAgain)
            coVerify(exactly = 1) { source.image(1, "r1", false, budget.encodedChars) }
            coVerify(exactly = 2) { source.image(2, "r1", false, budget.encodedChars) }
        }

    @Test
    fun `given a bitmap exceeds the cache byte budget, the image is requested twice, expected display results without retained references`() =
        runTest {
            // Given
            coEvery { source.image(1, "r1", false, budget.encodedChars) } returns encodedImage(32)
            val loader = loader(budget.copy(cacheBytes = 2000L))

            // When
            val first = checkNotNull(loader.load(1, "r1", false, 64))
            val second = checkNotNull(loader.load(1, "r1", false, 64))

            // Then
            assertEquals(32, first.width)
            assertNotSame(first, second)
            coVerify(exactly = 2) { source.image(1, "r1", false, budget.encodedChars) }
        }

    @Test
    fun `given concurrent requests for the same gallery image, the first releases the decode permit, expected the waiting request reuses the result`() =
        runTest {
            // Given
            val pending = CompletableDeferred<String>()
            coEvery {
                source.image(
                    1,
                    "r1",
                    false,
                    budget.encodedChars
                )
            } coAnswers { pending.await() }
            val loader = loader()

            // When
            val first = async { loader.load(1, "r1", false, 64) }
            val waiting = async { loader.load(1, "r1", false, 64) }
            runCurrent()
            pending.complete(encodedImage(32))

            // Then
            assertSame(checkNotNull(first.await()), waiting.await())
            coVerify(exactly = 1) { source.image(1, "r1", false, budget.encodedChars) }
        }

    @Test
    fun `given a gallery decode is waiting for storage, its caller cancels it, expected the next image can acquire the permit`() =
        runTest {
            // Given
            val pending = CompletableDeferred<String>()
            coEvery {
                source.image(
                    1,
                    "r1",
                    false,
                    budget.encodedChars
                )
            } coAnswers { pending.await() }
            coEvery { source.image(2, "r1", false, budget.encodedChars) } returns encodedImage(32)
            val loader = loader()
            val first = async { loader.load(1, "r1", false, 64) }
            runCurrent()

            // When
            first.cancelAndJoin()
            val next = loader.load(2, "r1", false, 64)

            // Then
            assertTrue(first.isCancelled)
            assertEquals(32, checkNotNull(next).width)
        }

    @Test
    fun `given an old gallery revision is unavailable, an image is requested again after storage recovers, expected a successful fresh read`() =
        runTest {
            // Given
            val encoded = encodedImage(32)
            coEvery { source.image(1, "r1", false, budget.encodedChars) } returnsMany listOf(
                null,
                encoded
            )
            val loader = loader()

            // When
            val missing = loader.load(1, "r1", false, 64)
            val recovered = loader.load(1, "r1", false, 64)

            // Then
            assertNull(missing)
            assertEquals(32, checkNotNull(recovered).width)
        }

    @Test
    fun `given an unsaved generation result, its prefixed image is requested and a second exceeds the source limit, expected only the admitted image decoded`() =
        runTest {
            // Given
            val encoded = "data:image/png;base64,${encodedImage(32)}"
            val loader = loader(budget.copy(encodedChars = encoded.length))

            // When
            val admitted = loader.loadTransient("r1", encoded, false, 64)
            val rejected = loader.loadTransient("r2", encoded + " ", false, 64)
            val invalid = loader.loadTransient("r3", "not an image", false, 64)

            // Then
            assertEquals(32, checkNotNull(admitted).width)
            assertNull(rejected)
            assertNull(invalid)
            coVerify(exactly = 0) { source.image(any(), any(), any(), any()) }
        }

    /**
     * Uses the real Android decoder with a test scheduler for deterministic storage coordination.
     *
     * @param limits Retention and admission constraints for the requested scenario.
     *
     * @author Dmitriy Moroz
     */
    private fun TestScope.loader(limits: GalleryMemoryBudget = budget): BoundedGalleryImageLoader {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = mockk<DispatchersProvider> { every { io } returns dispatcher }
        return BoundedGalleryImageLoader(source, PlatformGalleryImageDecoder(), limits, dispatchers)
    }

    /**
     * Uses the Android PNG encoder to generate a square gallery source.
     *
     * @param edge Original image size in pixels.
     *
     * @author Dmitriy Moroz
     */
    private fun encodedImage(edge: Int): String {
        val bitmap = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888)
        return try {
            bitmap.eraseColor(Color.BLUE)
            ByteArrayOutputStream().use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            bitmap.recycle()
        }
    }
}
