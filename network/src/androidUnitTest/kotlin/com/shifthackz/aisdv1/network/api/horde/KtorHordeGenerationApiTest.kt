package com.shifthackz.aisdv1.network.api.horde

import com.shifthackz.aisdv1.network.request.HordeGenerationAsyncRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.ContentType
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
 * Verifies the Horde client request lifecycle and the boundary between API and image credentials.
 *
 * @author Dmitriy Moroz
 */
class KtorHordeGenerationApiTest {
    @Test
    fun `given a Horde generation request, submit polling and image download complete, expected job metadata and no API key on the download`() =
        runTest {
            // Given
            val job = "job-fixture"
            val image = byteArrayOf(34, 45, 56)
            val engine = MockEngine { data ->
                when (data.url.encodedPath) {
                    "/api/v2/generate/async" -> respond(
                        """{"id":"$job","kudos":3.5}""",
                        headers = jsonHeaders
                    )

                    "/api/v2/generate/check/$job" -> respond(
                        """{"done":false,"queue_position":2,"wait_time":15}""",
                        headers = jsonHeaders
                    )

                    "/api/v2/generate/status/$job" -> respond(
                        """{"done":true,"generations":[{"img":"https://images.example.com/output.webp","seed":"77"}]}""",
                        headers = jsonHeaders
                    )

                    "/output.webp" -> respond(image)
                    else -> error("Unexpected endpoint ${data.url.encodedPath}")
                }
            }
            val request = HordeGenerationAsyncRequest(
                prompt = "Snowy hills###grain",
                params = HordeGenerationAsyncRequest.Params(7f, 768, 512, 24, "77", null),
                nsfw = false,
                sourceProcessing = null,
                sourceImage = null,
            )

            // When
            HttpClient(engine) { expectSuccess = true }.use { client ->
                val api = KtorHordeGenerationApi(client, BASE_URL)
                val submitted = api.generateAsync(API_KEY, request)
                val progress = api.checkGeneration(API_KEY, requireNotNull(submitted.id))
                val finished = api.checkStatus(API_KEY, job)
                val result = requireNotNull(finished.generations).single()
                val bytes = api.downloadImage(requireNotNull(result.img))

                // Then
                assertEquals(job, submitted.id)
                assertEquals(3.5, submitted.kudos)
                assertEquals(2, progress.queuePosition)
                assertEquals(15, progress.waitTime)
                assertEquals(true, finished.done)
                assertEquals("77", result.seed)
                assertArrayEquals(image, bytes)
            }
            val history = engine.requestHistory
            assertEquals(
                listOf(HttpMethod.Post, HttpMethod.Get, HttpMethod.Get, HttpMethod.Get),
                history.map { it.method })
            assertTrue(
                history.take(3)
                    .all { it.headers["apikey"] == API_KEY && it.headers[HttpHeaders.UserAgent] == "SDAI" })
            assertEquals("images.example.com", history.last().url.host)
            assertNull(history.last().headers["apikey"])
            val fields =
                Json.parseToJsonElement((history.first().body as TextContent).text).jsonObject
            assertEquals(request.prompt, fields.getValue("prompt").jsonPrimitive.content)
            assertEquals(
                "768",
                fields.getValue("params").jsonObject.getValue("width").jsonPrimitive.content
            )
        }

    @Test
    fun `given a verified Horde account and a queued job, cancellation is requested, expected DELETE for that job with caller credentials`() =
        runTest {
            // Given
            val engine = MockEngine { data ->
                when (data.method) {
                    HttpMethod.Get -> respond("""{"id":42}""", headers = jsonHeaders)
                    HttpMethod.Delete -> respond("{}", headers = jsonHeaders)
                    else -> error("Unexpected request method ${data.method}")
                }
            }

            // When
            val user = HttpClient(engine) { expectSuccess = true }.use { client ->
                val api = KtorHordeGenerationApi(client, BASE_URL)
                api.checkHordeApiKey(API_KEY).also { api.cancelRequest(API_KEY, "queued-job") }
            }

            // Then
            assertEquals(42, user.id)
            assertEquals(
                listOf("/api/v2/find_user", "/api/v2/generate/status/queued-job"),
                engine.requestHistory.map { it.url.encodedPath })
            assertEquals(HttpMethod.Delete, engine.requestHistory.last().method)
            assertTrue(engine.requestHistory.all { it.headers["apikey"] == API_KEY })
        }

    @Test
    fun `given an expired Horde job, status polling returns not found, expected HTTP failure propagated`() =
        runTest {
            // Given
            val engine = MockEngine { respond("", status = HttpStatusCode.NotFound) }

            // When
            val failure = HttpClient(engine) { expectSuccess = true }.use { client ->
                runCatching {
                    KtorHordeGenerationApi(client, BASE_URL).checkStatus(
                        API_KEY,
                        "expired"
                    )
                }.exceptionOrNull()
            }

            // Then
            assertTrue(failure is ClientRequestException)
            assertEquals(
                HttpStatusCode.NotFound,
                (failure as ClientRequestException).response.status
            )
            assertEquals(
                "/api/v2/generate/status/expired",
                engine.requestHistory.single().url.encodedPath
            )
        }

    private companion object {
        const val BASE_URL = "https://horde.example.com"
        const val API_KEY = "fixture-key"
        val jsonHeaders =
            headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    }
}
