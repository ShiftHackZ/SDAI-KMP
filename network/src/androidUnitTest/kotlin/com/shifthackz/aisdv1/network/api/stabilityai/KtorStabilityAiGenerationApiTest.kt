package com.shifthackz.aisdv1.network.api.stabilityai

import com.shifthackz.aisdv1.network.model.StabilityTextPromptRaw
import com.shifthackz.aisdv1.network.request.StabilityTextToImageRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests Stability AI request generation and provider error handling at the HTTP client boundary.
 *
 * @author Dmitriy Moroz
 */
class KtorStabilityAiGenerationApiTest {
    @Test
    fun `given Stability account and balance, validation and credit lookup requested, expected separate authenticated endpoints`() =
        runTest {
            // Given
            val engine = mockEngine("""{"credits":12.5}""")

            // When
            val credits = HttpClient(engine) { expectSuccess = true }.use {
                val api = KtorStabilityAiGenerationApi(it, BASE_URL)
                api.validateBearerToken(API_KEY)
                api.fetchCredits(API_KEY)
            }

            // Then
            assertEquals(12.5f, credits.credits)
            assertEquals(
                listOf("/v1/user/account", "/v1/user/balance"),
                engine.requestHistory.map { it.url.encodedPath })
            assertTrue(engine.requestHistory.all { it.method == HttpMethod.Get && it.hasBearerHeader() })
        }

    @Test
    fun `given weighted prompt and large seed, text generation submitted, expected wire fields and result metadata preserved`() =
        runTest {
            // Given
            val engine = mockEngine(
                """{"artifacts":[{"base64":"aW1hZ2U=","finishReason":"SUCCESS","seed":4242424242}]}""",
            )
            val request = StabilityTextToImageRequest(
                height = 512,
                width = 768,
                textPrompts = listOf(StabilityTextPromptRaw("Snowy forest", 1.0)),
                cfgScale = 7f,
                clipGuidancePreset = "NONE",
                sampler = "K_EULER",
                seed = 4_242_424_242L,
                steps = 18,
                stylePreset = null,
            )

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                KtorStabilityAiGenerationApi(it, BASE_URL).textToImage(API_KEY, ENGINE_ID, request)
            }

            // Then
            val sent = engine.requestHistory.single()
            assertEquals("/v1/generation/$ENGINE_ID/text-to-image", sent.url.encodedPath)
            assertEquals(HttpMethod.Post, sent.method)
            assertTrue(sent.hasBearerHeader())
            val body = Json.parseToJsonElement((sent.body as TextContent).text).jsonObject
            assertEquals(
                "Snowy forest",
                body.getValue("text_prompts").jsonArray.single().jsonObject.getValue("text").jsonPrimitive.content
            )
            assertEquals("4242424242", body.getValue("seed").jsonPrimitive.content)
            assertEquals(4_242_424_242.0, result.artifacts?.single()?.seed)
            assertEquals("SUCCESS", result.artifacts?.single()?.finishReason)
        }

    @Test
    fun `given an initial image and generation parameters, image generation submitted, expected multipart upload and response artifact`() =
        runTest {
            // Given
            val engine = mockEngine("""{"artifacts":[{"base64":"aW1hZ2U="}]}""")
            val inputImage = byteArrayOf(1, 2, 3)
            val parameters = mapOf("image_strength" to "0.4", "text_prompts[0][text]" to "Forest")

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                KtorStabilityAiGenerationApi(it, BASE_URL).imageToImage(
                    API_KEY,
                    ENGINE_ID,
                    inputImage,
                    parameters
                )
            }

            // Then
            val sent = engine.requestHistory.single()
            assertEquals("/v1/generation/$ENGINE_ID/image-to-image", sent.url.encodedPath)
            assertEquals(HttpMethod.Post, sent.method)
            assertTrue(sent.hasBearerHeader())
            assertTrue(sent.body is MultiPartFormDataContent)
            assertEquals("aW1hZ2U=", result.artifacts?.single()?.base64)
        }

    @Test
    fun `given a structured Stability error, validation denied, expected provider diagnostic propagated`() =
        runTest {
            // Given
            val engine = mockEngine("""{"message":"Key is invalid"}""", HttpStatusCode.Unauthorized)

            // When
            val failure = HttpClient(engine) { expectSuccess = true }.use {
                runCatching {
                    KtorStabilityAiGenerationApi(
                        it,
                        BASE_URL
                    ).validateBearerToken(API_KEY)
                }
                    .exceptionOrNull()
            }

            // Then
            assertEquals("Key is invalid", failure?.message)
        }

    @Test
    fun `given a non JSON upstream error, balance lookup fails, expected original HTTP status retained`() =
        runTest {
            // Given
            val engine = mockEngine("Upstream unavailable", HttpStatusCode.ServiceUnavailable)

            // When
            val failure = HttpClient(engine) { expectSuccess = true }.use {
                runCatching { KtorStabilityAiGenerationApi(it, BASE_URL).fetchCredits(API_KEY) }
                    .exceptionOrNull()
            }

            // Then
            assertTrue(failure is ResponseException)
            assertEquals(
                HttpStatusCode.ServiceUnavailable,
                (failure as ResponseException).response.status
            )
        }

    /**
     * Records outgoing requests and returns one fixed provider response without contacting a server.
     *
     * @param body Provider response fixture.
     * @param status HTTP result the adapter should observe.
     * @author Dmitriy Moroz
     */
    private fun mockEngine(body: String, status: HttpStatusCode = HttpStatusCode.OK) = MockEngine {
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    private fun HttpRequestData.hasBearerHeader() =
        headers[HttpHeaders.Authorization] == "Bearer $API_KEY"

    private companion object {
        const val BASE_URL = "https://stability.example"
        const val API_KEY = "fixture-key"
        const val ENGINE_ID = "stable-diffusion-v1"
    }
}
