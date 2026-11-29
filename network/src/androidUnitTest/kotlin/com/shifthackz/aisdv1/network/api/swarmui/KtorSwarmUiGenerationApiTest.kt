package com.shifthackz.aisdv1.network.api.swarmui

import com.shifthackz.aisdv1.network.auth.BasicHttpAuthorization
import com.shifthackz.aisdv1.network.exception.SwarmUiBadSessionException
import com.shifthackz.aisdv1.network.request.SwarmUiGenerationRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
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
 * Verifies regular SwarmUI generation transport and original image retrieval.
 *
 * @author Dmitriy Moroz
 */
class KtorSwarmUiGenerationApiTest {
    private val root = "https://images.example.test/swarm"
    private val request = SwarmUiGenerationRequest(
        sessionId = "session-fixture",
        model = "forest.safetensors",
        initImage = null,
        initImageCreativity = null,
        images = 2,
        prompt = "A lake surrounded by fir trees",
        negativePrompt = "blur",
        width = 768,
        height = 512,
        seed = "42",
        variationSeed = null,
        variationSeedStrength = null,
        cfgScale = 7f,
        steps = 24,
    )

    @Test
    fun `given a SwarmUI instance lives under a reverse proxy, text generation sends a batch, expected captured session and model with both image references`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("""{"images":["/Output/one.png","/Output/two.png"]}""") }
            val authorization = BasicHttpAuthorization("test-account", "test-value")

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                KtorSwarmUiGenerationApi(it).generate(root, request, authorization)
            }

            // Then
            assertEquals(listOf("/Output/one.png", "/Output/two.png"), result.images)
            val sent = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, sent.method)
            assertEquals("/swarm/API/GenerateText2Image", sent.url.encodedPath)
            assertTrue(sent.headers[HttpHeaders.Authorization].orEmpty().startsWith("Basic "))
            val body = Json.parseToJsonElement((sent.body as TextContent).text).jsonObject
            assertEquals(request.sessionId, body["session_id"]?.jsonPrimitive?.content)
            assertEquals(request.model, body["model"]?.jsonPrimitive?.content)
            assertEquals(request.prompt, body["prompt"]?.jsonPrimitive?.content)
            assertEquals("2", body["images"]?.jsonPrimitive?.content)
        }

    @Test
    fun `given SwarmUI is editing a source image without credentials, generation submits the source, expected creativity and original input serialized`() =
        runTest {
            // Given
            val engine = MockEngine { respond("""{"images":["/Output/edited.png"]}""") }
            val imageRequest =
                request.copy(initImage = "aW1hZ2U=", initImageCreativity = "0.4", images = 1)

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                KtorSwarmUiGenerationApi(it).generate(root, imageRequest, null)
            }

            // Then
            assertEquals(listOf("/Output/edited.png"), result.images)
            val sent = engine.requestHistory.single()
            assertNull(sent.headers[HttpHeaders.Authorization])
            val body = Json.parseToJsonElement((sent.body as TextContent).text).jsonObject
            assertEquals("aW1hZ2U=", body["initimage"]?.jsonPrimitive?.content)
            assertEquals("0.4", body["initimagecreativity"]?.jsonPrimitive?.content)
        }

    @Test
    fun `given a SwarmUI generation session has expired, one request receives unauthorized, expected session failure for the caller`() =
        runTest {
            // Given
            val engine = MockEngine {
                respond(
                    """{"error":"Session expired"}""",
                    HttpStatusCode.Unauthorized
                )
            }

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                runCatching { KtorSwarmUiGenerationApi(it).generate(root, request, null) }
            }

            // Then
            assertTrue(result.exceptionOrNull() is SwarmUiBadSessionException)
            assertEquals(1, engine.requestHistory.size)
        }

    @Test
    fun `given a SwarmUI account is forbidden from generating, the request is rejected, expected the original HTTP error`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("""{"error":"Forbidden"}""", HttpStatusCode.Forbidden) }

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                runCatching { KtorSwarmUiGenerationApi(it).generate(root, request, null) }
            }

            // Then
            val error = result.exceptionOrNull() as ClientRequestException
            assertEquals(HttpStatusCode.Forbidden, error.response.status)
            assertEquals(1, engine.requestHistory.size)
        }

    @Test
    fun `given SwarmUI returned an image path, the original is fetched, expected exact response bytes and download authorization`() =
        runTest {
            // Given
            val bytes = byteArrayOf(4, 12, 24, 65)
            val engine = MockEngine { respond(bytes) }
            val authorization = BasicHttpAuthorization("test-account", "test-value")
            val imageUrl = "$root/Output/result.png"

            // When
            val image = HttpClient(engine) { expectSuccess = true }.use {
                KtorSwarmUiGenerationApi(it).downloadImage(imageUrl, authorization)
            }

            // Then
            assertArrayEquals(bytes, image)
            val sent = engine.requestHistory.single()
            assertEquals(HttpMethod.Get, sent.method)
            assertEquals(imageUrl, sent.url.toString())
            assertTrue(sent.headers[HttpHeaders.Authorization].orEmpty().startsWith("Basic "))
        }
}
