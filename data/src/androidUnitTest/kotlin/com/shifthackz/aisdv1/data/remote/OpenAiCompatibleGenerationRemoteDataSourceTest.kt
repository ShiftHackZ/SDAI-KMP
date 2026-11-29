package com.shifthackz.aisdv1.data.remote

import android.graphics.Bitmap
import com.shifthackz.aisdv1.data.mocks.mockTextToImagePayload
import com.shifthackz.aisdv1.domain.entity.AiGenerationResult
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleConnection
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleHttpFailure
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleImageFailure
import com.shifthackz.aisdv1.network.api.openaicompatible.OpenAiCompatibleApi
import com.shifthackz.aisdv1.network.api.openaicompatible.OpenAiCompatibleHttpException
import com.shifthackz.aisdv1.network.request.OpenAiCompatibleRequest
import com.shifthackz.aisdv1.network.response.OpenAiCompatibleImage
import com.shifthackz.aisdv1.network.response.OpenAiCompatibleResponse
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import kotlin.io.encoding.Base64

/**
 * Verifies the compatible-server adapter's image admission and result metadata.
 *
 * @author Dmitriy Moroz
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpenAiCompatibleGenerationRemoteDataSourceTest {
    private val api = mockk<OpenAiCompatibleApi>()
    private val remote = KtorOpenAiCompatibleGenerationRemoteDataSource(api)
    private val url = "https://images.example.test/api/v1"
    private val imageUrl = "https://cdn.example.test/output.png"
    private val payload = mockTextToImagePayload.copy(
        prompt = "Mountain sunrise",
        negativePrompt = "Blur",
        width = 512,
        height = 384,
        openAiCompatibleModel = " sketch-model ",
    )

    @Test
    fun `given a configured image server, discovery accepts the request, expected a reachable connection`() =
        runTest {
            // Given
            coEvery { api.probe(url, "token") } returns true

            // When
            val connection = remote.probe(url, "token")

            // Then
            assertEquals(OpenAiCompatibleConnection.REACHABLE, connection)
        }

    @Test
    fun `given a configured image server, discovery is unsupported, expected an unverified connection`() =
        runTest {
            // Given
            coEvery { api.probe(url, "") } returns false

            // When
            val connection = remote.probe(url, "")

            // Then
            assertEquals(OpenAiCompatibleConnection.UNVERIFIED, connection)
        }

    @Test
    fun `given the first compatible server result has inline image bytes, generation completes, expected one request and actual image metadata`() =
        runTest {
            // Given
            val encoded = Base64.Default.encode(imageBytes())
            val request = OpenAiCompatibleRequest("sketch-model", payload.prompt, "512x384")
            coEvery { api.generate(url, "token", request) } returns OpenAiCompatibleResponse(
                listOf(
                    OpenAiCompatibleImage(encoded.chunked(20).joinToString("\n"), imageUrl),
                    OpenAiCompatibleImage(url = "https://cdn.example.test/second.png"),
                ),
            )

            // When
            val result = remote.textToImage(url, "token", payload)

            // Then
            assertEquals(encoded, result.image)
            assertEquals(8, result.width)
            assertEquals(5, result.height)
            assertEquals("sketch-model", result.modelName)
            assertEquals(payload.prompt, result.prompt)
            assertEquals("", result.negativePrompt)
            assertEquals("", result.seed)
            assertEquals(0, result.samplingSteps)
            assertEquals(AiGenerationResult.Type.TEXT_TO_IMAGE, result.type)
            assertTrue(result.createdAt > 0)
            coVerify(exactly = 1) { api.generate(url, "token", request) }
            coVerify(exactly = 0) { api.downloadImage(any()) }
        }

    @Test
    fun `given compatible server results contain an image URL, the image is downloaded, expected valid gallery image bytes and decoded dimensions`() =
        runTest {
            // Given
            val image = imageBytes()
            coEvery { api.generate(url, "", any()) } returns OpenAiCompatibleResponse(
                listOf(OpenAiCompatibleImage(base64 = " ", url = imageUrl)),
            )
            coEvery { api.downloadImage(imageUrl) } returns image

            // When
            val result = remote.textToImage(url, "", payload)

            // Then
            assertEquals(Base64.Default.encode(image), result.image)
            assertEquals(8, result.width)
            assertEquals(5, result.height)
            coVerify(exactly = 1) { api.downloadImage(imageUrl) }
        }

    @Test
    fun `given compatible server generation replies without usable image data, the result is resolved, expected image failure for each response shape`() =
        runTest {
            // Given
            val responses = listOf(
                OpenAiCompatibleResponse(),
                OpenAiCompatibleResponse(listOf(OpenAiCompatibleImage())),
                OpenAiCompatibleResponse(
                    listOf(OpenAiCompatibleImage(Base64.Default.encode("No image".encodeToByteArray()))),
                ),
            )
            coEvery { api.generate(url, "", any()) } returnsMany responses

            // When
            val failures = responses.map {
                runCatching { remote.textToImage(url, "", payload) }.exceptionOrNull()
            }

            // Then
            assertTrue(failures.all { it is OpenAiCompatibleImageFailure })
        }

    @Test
    fun `given an image download receives a server status failure, generation resolves the URL, expected the original status in the domain failure`() =
        runTest {
            // Given
            coEvery { api.generate(url, "", any()) } returns OpenAiCompatibleResponse(
                listOf(OpenAiCompatibleImage(url = imageUrl)),
            )
            coEvery { api.downloadImage(imageUrl) } throws OpenAiCompatibleHttpException(503)

            // When
            val failure = runCatching { remote.textToImage(url, "", payload) }.exceptionOrNull()

            // Then
            assertTrue(failure is OpenAiCompatibleHttpFailure)
            assertEquals(503, (failure as OpenAiCompatibleHttpFailure).statusCode)
        }

    @Test
    fun `given an in-flight compatible generation is canceled, the transport aborts, expected the original cancellation propagated`() =
        runTest {
            // Given
            val cancellation = CancellationException("Generation canceled")
            coEvery { api.generate(url, "", any()) } throws cancellation

            // When
            val failure = runCatching { remote.textToImage(url, "", payload) }.exceptionOrNull()

            // Then
            assertSame(cancellation, failure)
        }

    @Test
    fun `given compatible generation has no model or valid dimensions, a request is attempted, expected failure before transport`() =
        runTest {
            // Given
            val invalidPayloads = listOf(
                payload.copy(openAiCompatibleModel = " "),
                payload.copy(width = 0),
                payload.copy(height = -1),
            )

            // When
            val failures = invalidPayloads.map { invalid ->
                runCatching { remote.textToImage(url, "", invalid) }.exceptionOrNull()
            }

            // Then
            assertTrue(failures.all { it is OpenAiCompatibleImageFailure })
            coVerify(exactly = 0) { api.generate(any(), any(), any()) }
        }

    /**
     * Encodes an image with known dimensions using the Android PNG codec.
     *
     * @author Dmitriy Moroz
     */
    private fun imageBytes(): ByteArray {
        val bitmap = Bitmap.createBitmap(8, 5, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().use { stream ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                stream.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
