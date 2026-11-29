package com.shifthackz.aisdv1.feature.openaioauth.auth

import com.shifthackz.aisdv1.feature.openaioauth.api.ImageApi
import com.shifthackz.aisdv1.feature.openaioauth.api.OAuthApi
import com.shifthackz.aisdv1.feature.openaioauth.model.DeviceCodeResponse
import com.shifthackz.aisdv1.feature.openaioauth.model.DeviceLoginPrompt
import com.shifthackz.aisdv1.feature.openaioauth.model.DevicePollResponse
import com.shifthackz.aisdv1.feature.openaioauth.model.ImageData
import com.shifthackz.aisdv1.feature.openaioauth.model.ImageResponse
import com.shifthackz.aisdv1.feature.openaioauth.model.OAuthFailure
import com.shifthackz.aisdv1.feature.openaioauth.model.StoredSession
import com.shifthackz.aisdv1.feature.openaioauth.model.TokenResponse
import com.shifthackz.aisdv1.feature.openaioauth.storage.SessionStore
import com.shifthackz.aisdv1.network.client.GenerationTimeoutProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Exercises identity ownership and refresh through the OAuth manager and its typed request models.
 *
 * @author Dmitriy Moroz
 */
class OAuthSessionManagerTest {
    private val session = StoredSession(
        accessToken = "test-access",
        refreshToken = "test-refresh",
        accountId = "test-account",
        revision = "test-revision",
        expiresAtMillis = Long.MAX_VALUE,
    )
    private val store = MemorySessionStore(Json.encodeToString(session))

    @Test
    fun `given stored OAuth session, identity loaded and generation requested, expected existing credentials reused`() =
        runBlocking {
            // Given
            val requests = mutableListOf<String>()
            val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData =
                { request ->
                    requests.add(request.url.encodedPath)
                    assertEquals("Bearer test-access", request.headers[HttpHeaders.Authorization])
                    json(ImageResponse(listOf(ImageData("image-data"))))
                }

            // When
            val (identity, image) = withManager(handler) { manager ->
                val identity = requireNotNull(manager.currentIdentity())
                identity to manager.generate(identity, "Watercolor mountains", 512, 512)
            }

            // Then
            assertEquals(session.identity(), identity)
            assertEquals("image-data", image)
            assertEquals(listOf("/backend-api/codex/images/generations"), requests)
            assertEquals(Json.encodeToString(session), store.envelope)
        }

    @Test
    fun `given OAuth image request with rejected access token, server returns unauthorized, expected one refresh and one retry`() =
        runBlocking {
            // Given
            val authorization = mutableListOf<String?>()
            var refreshCount = 0
            val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData =
                { request ->
                    if (request.url.encodedPath == "/oauth/token") {
                        refreshCount++
                        json(TokenResponse(accessToken = "rotated-access", expiresIn = 3_600))
                    } else {
                        val header = request.headers[HttpHeaders.Authorization]
                        authorization.add(header)
                        if (header == "Bearer test-access") {
                            respond("", status = HttpStatusCode.Unauthorized)
                        } else {
                            json(ImageResponse(listOf(ImageData("image-data"))))
                        }
                    }
                }

            // When
            val (image, identity) = withManager(handler) { manager ->
                val identity = requireNotNull(manager.currentIdentity())
                manager.generate(
                    identity,
                    "Watercolor mountains",
                    512,
                    512
                ) to manager.identity.value
            }

            // Then
            assertEquals("image-data", image)
            assertEquals(1, refreshCount)
            assertEquals(listOf("Bearer test-access", "Bearer rotated-access"), authorization)
            assertEquals(session.identity(), identity)
            val rotated = Json.decodeFromString<StoredSession>(requireNotNull(store.envelope))
            assertEquals("rotated-access", rotated.accessToken)
            assertEquals(session.refreshToken, rotated.refreshToken)
            assertEquals(session.revision, rotated.revision)
        }

    @Test
    fun `given OAuth image request, provider reports service unavailable, expected original failure without replay`() =
        runBlocking {
            // Given
            val requests = mutableListOf<String>()
            val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData =
                { request ->
                    requests.add(request.url.encodedPath)
                    respond("", status = HttpStatusCode.ServiceUnavailable)
                }

            // When
            val outcome = withManager(handler) { manager ->
                val identity = requireNotNull(manager.currentIdentity())
                runCatching { manager.generate(identity, "Watercolor mountains", 512, 512) }
            }

            // Then
            val error = outcome.exceptionOrNull() as OAuthFailure
            assertEquals(OAuthFailure.Reason.HTTP, error.reason)
            assertEquals(HttpStatusCode.ServiceUnavailable.value, error.statusCode)
            assertEquals(listOf("/backend-api/codex/images/generations"), requests)
        }

    @Test
    fun `given OAuth image request with refreshed credentials, retry also returns unauthorized, expected failure without second refresh`() =
        runBlocking {
            // Given
            val paths = mutableListOf<String>()
            val imagePath = "/backend-api/codex/images/generations"

            // When
            val outcome = withManager({ request ->
                val path = request.url.encodedPath
                paths.add(path)
                when (path) {
                    "/oauth/token" -> json(
                        TokenResponse(
                            accessToken = "rotated-access",
                            expiresIn = 3_600
                        )
                    )

                    imagePath -> respond("", status = HttpStatusCode.Unauthorized)
                    else -> error("Unexpected request path: $path")
                }
            }) { manager ->
                val identity = requireNotNull(manager.currentIdentity())
                runCatching { manager.generate(identity, "Watercolor mountains", 512, 512) }
            }

            // Then
            val error = outcome.exceptionOrNull() as OAuthFailure
            assertEquals(OAuthFailure.Reason.HTTP, error.reason)
            assertEquals(HttpStatusCode.Unauthorized.value, error.statusCode)
            assertEquals(listOf(imagePath, "/oauth/token", imagePath), paths)
        }

    @Test
    fun `given stored OAuth session, stale identity requests generation, expected identity mismatch before transport`() =
        runBlocking {
            // Given
            val staleIdentity = session.identity().copy(revision = "previous-login")

            // When
            val outcome = withManager({ error("Unexpected network request") }) { manager ->
                runCatching { manager.generate(staleIdentity, "Watercolor mountains", 512, 512) }
            }

            // Then
            val error = outcome.exceptionOrNull() as OAuthFailure
            assertEquals(OAuthFailure.Reason.IDENTITY_CHANGED, error.reason)
            assertEquals(Json.encodeToString(session), store.envelope)
        }

    @Test
    fun `given expired OAuth credentials, refresh grant is refused, expected session removed without inference`() =
        runBlocking {
            // Given
            store.envelope = Json.encodeToString(
                StoredSession(
                    session.accessToken,
                    session.refreshToken,
                    session.accountId,
                    session.revision,
                    1L
                )
            )
            val requests = mutableListOf<String>()

            // When
            val (outcome, identity) = withManager({ request ->
                requests.add(request.url.encodedPath)
                respond("", status = HttpStatusCode.BadRequest)
            }) { manager ->
                val before = requireNotNull(manager.currentIdentity())
                runCatching {
                    manager.generate(
                        before,
                        "Watercolor mountains",
                        512,
                        512
                    )
                } to manager.identity.value
            }

            // Then
            val error = outcome.exceptionOrNull() as OAuthFailure
            assertEquals(OAuthFailure.Reason.LOGIN_REQUIRED, error.reason)
            assertEquals(listOf("/oauth/token"), requests)
            assertNull(store.envelope)
            assertNull(identity)
        }

    @Test
    fun `given valid OAuth login, logout clears the session, expected queued result rejected before persistence`() =
        runBlocking {
            // Given
            val effects = mutableListOf<String>()

            // When
            val (outcome, identity) = withManager({ error("Unexpected network request") }) { manager ->
                val original = requireNotNull(manager.currentIdentity())
                manager.logout()
                runCatching { manager.withIdentity(original) { effects += "persisted" } } to manager.identity.value
            }

            // Then
            val error = outcome.exceptionOrNull() as OAuthFailure
            assertEquals(OAuthFailure.Reason.LOGIN_REQUIRED, error.reason)
            assertEquals(emptyList<String>(), effects)
            assertNull(store.envelope)
            assertNull(identity)
        }

    @Test
    fun `given malformed stored OAuth session, device sign in completes, expected complete replacement and new identity`() =
        runBlocking {
            // Given
            store.envelope = "unreadable session"
            val accountClaims =
                """{"https://api.openai.com/auth":{"chatgpt_account_id":"replacement-account"}}"""
            val claims = Base64.UrlSafe.encode(accountClaims.encodeToByteArray())
            val prompts = mutableListOf<DeviceLoginPrompt>()
            val paths = mutableListOf<String>()
            val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData =
                { request ->
                    val path = request.url.encodedPath
                    paths.add(path)
                    when (path) {
                        "/api/accounts/deviceauth/usercode" ->
                            json(
                                DeviceCodeResponse(
                                    deviceAuthId = "test-challenge",
                                    usercode = "CODE-TEST"
                                )
                            )

                        "/api/accounts/deviceauth/token" ->
                            json(DevicePollResponse("test-code", "test-verifier", "test-challenge"))

                        "/oauth/token" ->
                            json(
                                TokenResponse(
                                    "new-access",
                                    "new-refresh",
                                    "test.$claims.test",
                                    3_600
                                )
                            )

                        else -> error("Unexpected OAuth request path: $path")
                    }
                }

            // When
            val (identity, observed) = withManager(handler) { manager ->
                manager.login { prompts.add(it) } to manager.identity.value
            }

            // Then
            assertEquals("replacement-account", identity.accountId)
            assertEquals(identity, observed)
            assertEquals(
                listOf(DeviceLoginPrompt("CODE-TEST", "${OAuthApi.AUTH}/codex/device")),
                prompts
            )
            assertEquals(
                listOf(
                    "/api/accounts/deviceauth/usercode",
                    "/api/accounts/deviceauth/token",
                    "/oauth/token"
                ),
                paths,
            )
            val stored = Json.decodeFromString<StoredSession>(requireNotNull(store.envelope))
            assertEquals(identity, stored.identity())
        }

    /**
     * Runs the manager with its production transport and a local, recorded HTTP boundary.
     *
     * @param handler Responds to requests produced by the application client.
     * @param test Drives the public manager contract.
     * @author Dmitriy Moroz
     */
    private suspend fun <T> withManager(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
        test: suspend (OAuthSessionManager) -> T,
    ): T = HttpClient(MockEngine(handler)).use { client ->
        test(
            OAuthSessionManager(
                OAuthApi(client),
                ImageApi(client, GenerationTimeoutProvider.Default),
                store
            )
        )
    }

    /**
     * Encodes wire fixtures using the same serialized models consumed by the service client.
     *
     * @param value Typed successful HTTP response.
     * @author Dmitriy Moroz
     */
    private inline fun <reified T> MockRequestHandleScope.json(value: T): HttpResponseData =
        respond(
            Json.encodeToString(value),
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
        )
}

/**
 * In-memory protected-store boundary for observing whole-envelope replacement in session unit tests.
 *
 * @param envelope Initial serialized session visible to the first read.
 * @author Dmitriy Moroz
 */
private class MemorySessionStore(var envelope: String?) : SessionStore {
    override fun read(): String? = envelope

    override fun replace(value: String?) {
        envelope = value
    }
}
