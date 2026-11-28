package com.shifthackz.aisdv1.network.api.sdai

import com.shifthackz.aisdv1.network.client.NetworkUsageCategory
import com.shifthackz.aisdv1.network.client.NetworkUsageCounter
import com.shifthackz.aisdv1.network.client.ResponseSizeLimitException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises donation HTTP decoding, request configuration and traffic accounting with the canonical website feed.
 *
 * @author Dmitriy Moroz
 */
class DonationApiTest {
    private val feed
        get() = requireNotNull(javaClass.getResourceAsStream("/donations.json"))
            .bufferedReader().use { it.readText() }

    @Test
    fun `given donation API and the website catalog, feed is fetched, expected metadata route deadline and grouped currencies`() =
        runBlocking {
            // Given
            var request: HttpRequestData? = null
            val client = client { request = it; respond(feed) }

            // When
            val response = client.use { api(it).fetchDonationOptions() }

            // Then
            val sent = requireNotNull(request)
            assertEquals("https://metadata.example/donations.json", sent.url.toString())
            assertEquals(HttpMethod.Get, sent.method)
            assertEquals(
                8_000L,
                sent.getCapabilityOrNull(HttpTimeoutCapability)?.requestTimeoutMillis
            )
            assertEquals(
                listOf(
                    "bitcoin",
                    "ethereum",
                    "bnb-smart-chain",
                    "base",
                    "bnb-beacon-chain"
                ), response.groups.map { it.id })
            assertEquals(
                listOf("ETH", "USDT", "USDC"),
                response.groups[1].options.single().assets.map { it.symbol })
            assertEquals(false, response.groups.last().isEnabled)
        }

    @Test
    fun `given donation API and an additive future publication, feed is decoded, expected version metadata accepted and unknown fields ignored`() =
        runBlocking {
            // Given
            val updated =
                feed.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99, \"futureField\": true")
            val client = client { respond(updated) }

            // When
            val response = client.use { api(it).fetchDonationOptions() }

            // Then
            assertEquals(99, response.schemaVersion)
            assertEquals(5, response.groups.size)
        }

    @Test
    fun `given donation API and configuration traffic tracking, feed is fetched, expected exact UTF-8 response bytes counted`() =
        runBlocking {
            // Given
            val original = NetworkUsageCounter.recorder
            val usage = mutableListOf<Pair<NetworkUsageCategory, Long>>()
            val json = feed
            NetworkUsageCounter.recorder = { category, bytes -> usage += category to bytes }

            // When
            try {
                client { respond(json) }.use { api(it).fetchDonationOptions() }
            } finally {
                NetworkUsageCounter.recorder = original
            }

            // Then
            assertEquals(
                listOf(NetworkUsageCategory.CONFIGS to json.encodeToByteArray().size.toLong()),
                usage
            )
        }

    @Test
    fun `given donation API and HTTP failure, valid JSON arrives with an error status, expected original status failure`() =
        runBlocking {
            // Given
            val client = client { respond(feed, HttpStatusCode.ServiceUnavailable) }

            // When
            val error =
                client.use { runCatching { api(it).fetchDonationOptions() }.exceptionOrNull() }

            // Then
            assertEquals(
                HttpStatusCode.ServiceUnavailable,
                (error as? ResponseException)?.response?.status
            )
        }

    @Test
    fun `given donation API and malformed content, required catalog fields are absent, expected decoding failure`() =
        runBlocking {
            // Given
            val client = client { respond("""{"schemaVersion":1}""") }

            // When
            val error =
                client.use { runCatching { api(it).fetchDonationOptions() }.exceptionOrNull() }

            // Then
            assertTrue(error is SerializationException)
        }

    @Test
    fun `given donation API and an oversized response, declared size exceeds the metadata limit, expected bounded response failure`() =
        runBlocking {
            // Given
            val client = client {
                respond(
                    feed,
                    headers = headersOf(HttpHeaders.ContentLength, (4 * 1024 * 1024 + 1).toString())
                )
            }

            // When
            val error =
                client.use { runCatching { api(it).fetchDonationOptions() }.exceptionOrNull() }

            // Then
            assertTrue(error is ResponseSizeLimitException)
        }

    @Test
    fun `given donation API during a request, transport is cancelled, expected cancellation propagates`() =
        runBlocking {
            // Given
            val cancellation = CancellationException("Route closed")
            val client = client { throw cancellation }

            // When
            val error =
                client.use { runCatching { api(it).fetchDonationOptions() }.exceptionOrNull() }

            // Then
            assertTrue(error is CancellationException)
        }

    /**
     * Builds the same timeout-capable Ktor pipeline while isolating the remote transport.
     *
     * @param handler Response producer for a single request.
     * @author Dmitriy Moroz
     */
    private fun client(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        HttpClient(MockEngine(handler)) { expectSuccess = true; install(HttpTimeout) }

    /**
     * Binds the production API to a metadata host distinct from the reporting host.
     *
     * @param client Ktor pipeline owned and closed by the test.
     * @author Dmitriy Moroz
     */
    private fun api(client: HttpClient) =
        KtorSdaiAppApi(client, "https://metadata.example", "https://reports.example")
}
