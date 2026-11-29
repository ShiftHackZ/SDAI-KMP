package com.shifthackz.aisdv1.network.api.huggingface

import com.shifthackz.aisdv1.network.request.HuggingFaceGenerationRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import java.util.Base64
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks Hugging Face's generation payload and loading retry rules through the actual Ktor API.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KtorHuggingFaceGenerationApiTest {
    private val imageBase64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jV1sAAAAASUVORK5CYII="
    private val png = Base64.getDecoder().decode(imageBase64)

    @Test
    fun `given an inference token is validated, the API check is sent, expected whoami path under the configured API root`() =
        runTest {
            // Given
            val engine = MockEngine { respond("""{"name":"test-user"}""") }

            // When
            HttpClient(engine) {
                expectSuccess = true
            }.use { client -> api(client).validateBearerToken(TOKEN) }

            // Then
            val sent = engine.requestHistory.single()
            assertEquals(HttpMethod.Get, sent.method)
            assertEquals("/service/api/whoami-v2", sent.url.encodedPath)
            assertEquals("Bearer $TOKEN", sent.headers[HttpHeaders.Authorization])
        }

    @Test
    fun `given a text prompt and numeric seed, inference generates an image, expected image bytes and seed sent as a number`() =
        runTest {
            // Given
            val engine = MockEngine {
                respond(
                    png,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Image.PNG.toString())
                )
            }
            val request = HuggingFaceGenerationRequest(
                inputs = "Watercolor forest",
                parameters = HuggingFaceGenerationRequest.Parameters(
                    width = 512,
                    height = 768,
                    seed = 8123L
                ),
            )

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use { client ->
                api(client).generate(TOKEN, MODEL, request)
            }

            // Then
            val sent = engine.requestHistory.single()
            val body = Json.parseToJsonElement((sent.body as TextContent).text).jsonObject
            val parameters = body.getValue("parameters").jsonObject
            assertEquals(HttpMethod.Post, sent.method)
            assertEquals("/inference/models/$MODEL", sent.url.encodedPath)
            assertEquals("Bearer $TOKEN", sent.headers[HttpHeaders.Authorization])
            assertEquals("image/png", sent.headers[HttpHeaders.Accept])
            assertEquals(request.inputs, body.getValue("inputs").jsonPrimitive.content)
            assertEquals(8123L, parameters.getValue("seed").jsonPrimitive.long)
            assertFalse(parameters.getValue("seed").jsonPrimitive.isString)
            assertNull(parameters["prompt"])
            assertArrayEquals(png, result)
        }

    @Test
    fun `given an image editing prompt is submitted with source pixels, inference request is encoded, expected image input and guidance separated`() =
        runTest {
            // Given
            val engine = MockEngine { respond(png) }
            val request = HuggingFaceGenerationRequest(
                inputs = imageBase64,
                parameters = HuggingFaceGenerationRequest.Parameters(
                    prompt = "Add a mountain",
                    negativePrompt = "Low detail",
                    numInferenceSteps = 20,
                    guidanceScale = 6.5f,
                ),
            )

            // When
            HttpClient(engine) { expectSuccess = true }.use { client ->
                api(client).generate(
                    TOKEN,
                    MODEL,
                    request
                )
            }

            // Then
            val body =
                Json.parseToJsonElement((engine.requestHistory.single().body as TextContent).text).jsonObject
            val parameters = body.getValue("parameters").jsonObject
            assertEquals(imageBase64, body.getValue("inputs").jsonPrimitive.content)
            assertEquals("Add a mountain", parameters.getValue("prompt").jsonPrimitive.content)
            assertEquals("Low detail", parameters.getValue("negative_prompt").jsonPrimitive.content)
            assertEquals(20L, parameters.getValue("num_inference_steps").jsonPrimitive.long)
            assertEquals("6.5", parameters.getValue("guidance_scale").jsonPrimitive.content)
            assertNull(parameters["seed"])
        }

    @Test
    fun `given the selected model is temporarily unavailable, Hugging Face becomes ready, expected same inference request retried after its delay`() =
        runTest {
            // Given
            var attempts = 0
            val engine = MockEngine {
                attempts++
                if (attempts == 1) respond(
                    "Model loading",
                    HttpStatusCode.ServiceUnavailable
                ) else respond(png)
            }
            val request = HuggingFaceGenerationRequest("On-device model landscape")

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use { client ->
                api(client).generate(TOKEN, MODEL, request)
            }

            // Then
            assertEquals(2, engine.requestHistory.size)
            assertEquals(20_000L, currentTime)
            assertTrue(engine.requestHistory.map { (it.body as TextContent).text }
                .distinct().size == 1)
            assertArrayEquals(png, result)
        }

    @Test
    fun `given Hugging Face inference receives an internal error, generation fails, expected original server response and no retry`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("Failed inference", HttpStatusCode.InternalServerError) }
            val request = HuggingFaceGenerationRequest("Night landscape")

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use { client ->
                runCatching { api(client).generate(TOKEN, MODEL, request) }
            }

            // Then
            assertEquals(
                HttpStatusCode.InternalServerError,
                (result.exceptionOrNull() as ServerResponseException).response.status
            )
            assertEquals(1, engine.requestHistory.size)
            assertEquals(0L, currentTime)
        }

    @Test
    fun `given a token is unusable, the provider rejects authentication, expected authorization error and no generation request`() =
        runTest {
            // Given
            val engine = MockEngine { respond("Expired credential", HttpStatusCode.Unauthorized) }

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use { client ->
                runCatching { api(client).validateBearerToken(TOKEN) }
            }

            // Then
            assertEquals(
                HttpStatusCode.Unauthorized,
                (result.exceptionOrNull() as ClientRequestException).response.status
            )
            assertEquals(HttpMethod.Get, engine.requestHistory.single().method)
        }

    /**
     * Uses distinct configured roots to verify which route owns each provider operation.
     *
     * @param client Ktor client with the controlled response transport.
     * @author Dmitriy Moroz
     */
    private fun api(client: HttpClient) = KtorHuggingFaceGenerationApi(
        httpClient = client,
        apiBaseUrl = "https://huggingface.example.test/service",
        inferenceBaseUrl = "https://huggingface.example.test/inference",
    )

    private companion object {
        const val TOKEN = "fixture-token"
        const val MODEL = "provider/model"
    }
}
