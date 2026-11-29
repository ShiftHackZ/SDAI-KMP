package com.shifthackz.aisdv1.network.api.swarmui

import com.shifthackz.aisdv1.network.auth.BasicHttpAuthorization
import com.shifthackz.aisdv1.network.exception.SwarmUiBadSessionException
import com.shifthackz.aisdv1.network.request.SwarmUiModelsRequest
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks SwarmUI's model-discovery session, request serialization, and authorization errors.
 *
 * @author Dmitriy Moroz
 */
class KtorSwarmUiModelsApiTest {
    @Test
    fun `given a self hosted SwarmUI endpoint uses Basic authentication, discovery opens a session and lists checkpoints, expected credentials and session preserved`() =
        runTest {
            // Given
            val engine = MockEngine { request ->
                val json = when (request.url.encodedPath.substringAfterLast('/')) {
                    "GetNewSession" -> """{"session_id":"listing-fixture"}"""
                    "ListModels" -> """{"files":[{"name":"forest.safetensors","title":"Forest","author":"Test catalog"}]}"""
                    else -> error("Unexpected model discovery path ${request.url.encodedPath}")
                }
                respond(
                    json,
                    headers = headersOf(
                        HttpHeaders.ContentType,
                        ContentType.Application.Json.toString()
                    )
                )
            }
            val credentials = BasicHttpAuthorization("list-user", "fixture-password")

            // When
            val model = HttpClient(engine) { expectSuccess = true }.use { client ->
                val api = KtorSwarmUiModelsApi(client)
                val session = api.getNewSession(BASE_URL, credentials)
                api.fetchModels(
                    BASE_URL,
                    SwarmUiModelsRequest(
                        checkNotNull(session.sessionId),
                        "Stable-Diffusion",
                        "portraits",
                        2
                    ),
                    credentials,
                ).files?.single()
            }

            // Then
            assertEquals("forest.safetensors", model?.name)
            assertEquals("Forest", model?.title)
            assertEquals("Test catalog", model?.author)
            assertEquals(
                listOf("/swarm/API/GetNewSession", "/swarm/API/ListModels"),
                engine.requestHistory.map { it.url.encodedPath })
            engine.requestHistory.forEach {
                assertEquals(HttpMethod.Post, it.method)
                assertTrue(it.headers[HttpHeaders.Authorization].orEmpty().startsWith("Basic "))
            }
            val first = engine.requestHistory.first().body as TextContent
            assertTrue(Json.parseToJsonElement(first.text).jsonObject.isEmpty())
            val second = engine.requestHistory.last().body as TextContent
            val fields =
                Json.parseToJsonElement(second.text).jsonObject.mapValues { it.value.jsonPrimitive.content }
            assertEquals(
                mapOf(
                    "session_id" to "listing-fixture",
                    "subtype" to "Stable-Diffusion",
                    "path" to "portraits",
                    "depth" to "2"
                ),
                fields,
            )
        }

    @Test
    fun `given a SwarmUI server does not require credentials, an empty catalog is returned, expected an empty result and no authorization header`() =
        runTest {
            // Given
            val engine = MockEngine { respond("""{"files":[]}""") }
            val request = SwarmUiModelsRequest("listing-fixture", "Stable-Diffusion", "", 1)

            // When
            val files = HttpClient(engine) { expectSuccess = true }.use { client ->
                KtorSwarmUiModelsApi(client).fetchModels(BASE_URL, request, null).files
            }

            // Then
            assertTrue(checkNotNull(files).isEmpty())
            assertNull(engine.requestHistory.single().headers[HttpHeaders.Authorization])
        }

    @Test
    fun `given the SwarmUI listing session expires, model discovery receives unauthorized, expected a session error for callers to recover`() =
        runTest {
            // Given
            val engine = MockEngine {
                respond(
                    """{"error":"Expired session"}""",
                    HttpStatusCode.Unauthorized
                )
            }
            val request = SwarmUiModelsRequest("expired", "Stable-Diffusion", "", 1)

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use { client ->
                runCatching { KtorSwarmUiModelsApi(client).fetchModels(BASE_URL, request, null) }
            }

            // Then
            assertTrue(result.exceptionOrNull() is SwarmUiBadSessionException)
            assertEquals("/swarm/API/ListModels", engine.requestHistory.single().url.encodedPath)
        }

    @Test
    fun `given the SwarmUI server rejects session setup with forbidden, the request fails, expected original HTTP status preserved`() =
        runTest {
            // Given
            val engine =
                MockEngine { respond("""{"error":"Forbidden"}""", HttpStatusCode.Forbidden) }

            // When
            val result = HttpClient(engine) { expectSuccess = true }.use { client ->
                runCatching { KtorSwarmUiModelsApi(client).getNewSession(BASE_URL, null) }
            }

            // Then
            assertEquals(
                HttpStatusCode.Forbidden,
                (result.exceptionOrNull() as ClientRequestException).response.status
            )
            assertEquals("/swarm/API/GetNewSession", engine.requestHistory.single().url.encodedPath)
        }

    private companion object {
        const val BASE_URL = "https://self-hosted.example.test/swarm"
    }
}
