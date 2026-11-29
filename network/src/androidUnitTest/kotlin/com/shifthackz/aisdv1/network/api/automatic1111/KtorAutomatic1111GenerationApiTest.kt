package com.shifthackz.aisdv1.network.api.automatic1111

import com.shifthackz.aisdv1.network.auth.BasicHttpAuthorization
import com.shifthackz.aisdv1.network.request.ImageToImageRequest
import com.shifthackz.aisdv1.network.request.TextToImageRequest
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises the AUTOMATIC1111 generation transport using its production request models.
 *
 * @author Dmitriy Moroz
 */
class KtorAutomatic1111GenerationApiTest {
    private val root = "https://images.example.test/automatic"
    private val authorization = BasicHttpAuthorization("local-user", "test-value")

    @Test
    fun `given text generation is configured with a second high resolution pass, the request is sent, expected provider path and generation controls unchanged`() =
        runTest {
            // Given
            val engine = MockEngine { respond("""{"images":["b3V0cHV0"],"info":"complete"}""") }
            val request = TextToImageRequest(
                forceTaskId = "task-fixture",
                prompt = "Shoreline at dawn",
                negativePrompt = "blur",
                steps = 16,
                cfgScale = 7f,
                width = 512,
                height = 384,
                batchSize = 1,
                restoreFaces = false,
                seed = "42",
                subSeed = null,
                subSeedStrength = null,
                samplerIndex = "Euler a",
                scheduler = "Karras",
                enableHr = true,
                hrUpscaler = "Latent",
                hrScale = 2f,
            )

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                KtorAutomatic1111GenerationApi(it).textToImage(root, authorization, request)
            }

            // Then
            assertEquals(listOf("b3V0cHV0"), result.images)
            assertEquals("complete", result.info)
            val sent = engine.requestHistory.single()
            assertEquals(HttpMethod.Post, sent.method)
            assertEquals("/automatic/sdapi/v1/txt2img", sent.url.encodedPath)
            assertTrue(sent.headers[HttpHeaders.Authorization].orEmpty().startsWith("Basic "))
            val body = Json.parseToJsonElement((sent.body as TextContent).text).jsonObject
            assertEquals("task-fixture", body["force_task_id"]?.jsonPrimitive?.content)
            assertEquals("Karras", body["scheduler"]?.jsonPrimitive?.content)
            assertEquals("true", body["enable_hr"]?.jsonPrimitive?.content)
            assertEquals("Latent", body["hr_upscaler"]?.jsonPrimitive?.content)
            assertEquals("2.0", body["hr_scale"]?.jsonPrimitive?.content)
        }

    @Test
    fun `given an image editing request has an inpaint mask, generation posts it, expected original mask and edit controls serialized independently`() =
        runTest {
            // Given
            val engine = MockEngine { respond("""{"images":["ZWQ="]}""") }
            val request = ImageToImageRequest(
                initImages = listOf("aW1hZ2U="),
                includeInitImages = false,
                mask = "bWFzaw==",
                inPaintingMaskInvert = 1,
                inPaintFullResPadding = 28,
                inPaintingFill = 2,
                inPaintFullRes = true,
                maskBlur = 4,
                denoisingStrength = 0.45f,
                prompt = "Watercolor over the shoreline",
                negativePrompt = "blur",
                steps = 20,
                cfgScale = 6f,
                width = 512,
                height = 384,
                batchSize = 1,
                restoreFaces = false,
                seed = "12",
                subSeed = "13",
                subSeedStrength = 0.25f,
                samplerIndex = "Euler",
            )

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use {
                KtorAutomatic1111GenerationApi(it).imageToImage(root, null, request)
            }

            // Then
            assertEquals(listOf("ZWQ="), result.images)
            val sent = engine.requestHistory.single()
            assertEquals("/automatic/sdapi/v1/img2img", sent.url.encodedPath)
            assertNull(sent.headers[HttpHeaders.Authorization])
            val body = Json.parseToJsonElement((sent.body as TextContent).text).jsonObject
            assertEquals("bWFzaw==", body["mask"]?.jsonPrimitive?.content)
            assertEquals("1", body["inpainting_mask_invert"]?.jsonPrimitive?.content)
            assertEquals("28", body["inpaint_full_res_padding"]?.jsonPrimitive?.content)
            assertEquals("0.45", body["denoising_strength"]?.jsonPrimitive?.content)
            assertEquals("13", body["subseed"]?.jsonPrimitive?.content)
        }

    @Test
    fun `given a generation task is active on AUTOMATIC1111, progress is read, expected task status without transferring the current image`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("""{"progress":0.25,"current_task":"task-fixture","current_image":null}""") }

            // When
            val status = HttpClient(engine) { expectSuccess = true }.use {
                KtorAutomatic1111GenerationApi(it).progress(root, authorization)
            }

            // Then
            assertEquals("task-fixture", status.currentTask)
            assertEquals(0.25f, checkNotNull(status.progress), 0f)
            val sent = engine.requestHistory.single()
            assertEquals(HttpMethod.Get, sent.method)
            assertEquals("/automatic/sdapi/v1/progress", sent.url.encodedPath)
            assertEquals("true", sent.url.parameters["skip_current_image"])
            assertTrue(sent.headers[HttpHeaders.Authorization].orEmpty().startsWith("Basic "))
        }

    @Test
    fun `given a self hosted server is configured, the health check and request cancellation run, expected separate methods and preserved proxy path`() =
        runTest {
            // Given
            val engine = MockEngine { respond("{}") }

            // When
            HttpClient(engine) { expectSuccess = true }.use {
                val api = KtorAutomatic1111GenerationApi(it)
                api.healthCheck(root, null)
                api.interrupt(root, authorization)
            }

            // Then
            val (health, cancel) = engine.requestHistory
            assertEquals(HttpMethod.Get, health.method)
            assertEquals("/automatic", health.url.encodedPath)
            assertNull(health.headers[HttpHeaders.Authorization])
            assertEquals(HttpMethod.Post, cancel.method)
            assertEquals("/automatic/sdapi/v1/interrupt", cancel.url.encodedPath)
            assertTrue(cancel.headers[HttpHeaders.Authorization].orEmpty().startsWith("Basic "))
        }

    @Test
    fun `given progress polling is forbidden by AUTOMATIC1111, the request fails, expected the status available to the domain observer`() =
        runTest {
            // Given
            val engine = MockEngine { respond("{}", HttpStatusCode.Forbidden) }

            // When
            val failure = HttpClient(engine) { expectSuccess = true }.use {
                runCatching { KtorAutomatic1111GenerationApi(it).progress(root, authorization) }
                    .exceptionOrNull()
            }

            // Then
            assertEquals(
                HttpStatusCode.Forbidden,
                (failure as ClientRequestException).response.status
            )
        }
}
