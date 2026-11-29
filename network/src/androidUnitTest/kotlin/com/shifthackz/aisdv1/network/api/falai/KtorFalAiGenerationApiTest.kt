package com.shifthackz.aisdv1.network.api.falai

import com.shifthackz.aisdv1.network.request.FalAiImageToImageRequest
import com.shifthackz.aisdv1.network.request.FalAiTextToImageRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the Fal AI adapter's model discovery, submission, queue and output requests.
 *
 * @author Dmitriy Moroz
 */
class KtorFalAiGenerationApiTest {
    @Test
    fun `given Fal AI key validation, limited model listing requested, expected management host and provider auth scheme`() =
        runTest {
            // Given
            val engine = MockEngine { respond("{}") }

            // When
            HttpClient(engine).use {
                KtorFalAiGenerationApi(it, API_URL, QUEUE_URL).validateApiKey(
                    API_KEY
                )
            }

            // Then
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("api.example", request.url.host)
            assertEquals("/v1/models", request.url.encodedPath)
            assertEquals("1", request.url.parameters["limit"])
            assertEquals("Key $API_KEY", request.headers[HttpHeaders.Authorization])
        }

    @Test
    fun `given text to image options, generation submitted, expected model queue path and selected fields encoded`() =
        runTest {
            // Given
            val engine = MockEngine { respond("""{"request_id":"text-job","status":"IN_QUEUE"}""") }
            val input = FalAiTextToImageRequest(
                prompt = "Painted canyon",
                imageSize = "landscape_4_3",
                numInferenceSteps = 28,
                guidanceScale = 4f,
                seed = 7_854_321_000L,
            )

            // When
            val result = HttpClient(engine).use {
                KtorFalAiGenerationApi(it, API_URL, QUEUE_URL).submitTextToImage(
                    API_KEY,
                    "fal-ai/flux/dev",
                    input
                )
            }

            // Then
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("queue.example", request.url.host)
            assertEquals("/fal-ai/flux/dev", request.url.encodedPath)
            assertEquals("Key $API_KEY", request.headers[HttpHeaders.Authorization])
            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            assertEquals("landscape_4_3", body.getValue("image_size").jsonPrimitive.content)
            assertEquals("7854321000", body.getValue("seed").jsonPrimitive.content)
            assertEquals("text-job", result.requestId)
        }

    @Test
    fun `given image to image input, generation submitted, expected image and strength preserved on the wire`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("""{"request_id":"image-job","status":"IN_QUEUE"}""") }
            val input = FalAiImageToImageRequest(
                imageUrl = "data:image/png;base64,aW1hZ2U=",
                prompt = "Painted canyon",
                strength = 0.55f,
                numInferenceSteps = 28,
                guidanceScale = 4f,
            )

            // When
            val result = HttpClient(engine).use {
                KtorFalAiGenerationApi(it, API_URL, QUEUE_URL).submitImageToImage(
                    API_KEY,
                    "fal-ai/flux/dev/image-to-image",
                    input
                )
            }

            // Then
            val request = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/fal-ai/flux/dev/image-to-image", request.url.encodedPath)
            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            assertEquals(input.imageUrl, body.getValue("image_url").jsonPrimitive.content)
            assertEquals("0.55", body.getValue("strength").jsonPrimitive.content)
            assertEquals("image-job", result.requestId)
        }

    @Test
    fun `given completed Fal AI request, status and output fetched, expected queued result metadata and public image bytes`() =
        runTest {
            // Given
            val resultUrl = "$QUEUE_URL/requests/job-1"
            val cdnUrl = "https://assets.example/result.png"
            val image = byteArrayOf(1, 2, 3, 42)
            val engine = MockEngine { request ->
                when (request.url.toString()) {
                    "$resultUrl/status" -> respond("""{"status":"COMPLETED","response_url":"$resultUrl"}""")
                    resultUrl -> respond("""{"images":[{"url":"$cdnUrl","width":512,"height":768}],"seed":42}""")
                    cdnUrl -> respond(
                        image,
                        headers = headersOf(HttpHeaders.ContentType, "image/png")
                    )

                    else -> error("Unexpected request URL ${request.url}")
                }
            }

            // When
            val (status, result, output) = HttpClient(engine).use {
                val api = KtorFalAiGenerationApi(it, API_URL, QUEUE_URL)
                val status = api.getQueueStatus(API_KEY, "$resultUrl/status")
                val result = api.getQueueResult(API_KEY, requireNotNull(status.responseUrl))
                val output = api.downloadImage(requireNotNull(result.images?.single()?.url))
                Triple(status, result, output)
            }

            // Then
            assertEquals("COMPLETED", status.status)
            assertEquals(42L, result.seed)
            assertEquals(768, result.images?.single()?.height)
            assertArrayEquals(image, output)
            assertEquals(
                listOf("Key $API_KEY", "Key $API_KEY", null),
                engine.requestHistory.map { it.headers[HttpHeaders.Authorization] })
        }

    @Test
    fun `given queue response is unavailable, requested result fails, expected HTTP failure propagated without output request`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("""{"detail":"not found"}""", HttpStatusCode.NotFound) }

            // When
            val failure = HttpClient(engine) { expectSuccess = true }.use {
                runCatching {
                    KtorFalAiGenerationApi(it, API_URL, QUEUE_URL).getQueueResult(
                        API_KEY,
                        "$QUEUE_URL/requests/expired"
                    )
                }
                    .exceptionOrNull()
            }

            // Then
            assertTrue(failure is ResponseException)
            assertEquals(HttpStatusCode.NotFound, (failure as ResponseException).response.status)
            assertNull(engine.requestHistory.single().url.parameters["limit"])
        }

    private companion object {
        const val API_URL = "https://api.example"
        const val QUEUE_URL = "https://queue.example"
        const val API_KEY = "fixture-key"
    }
}
