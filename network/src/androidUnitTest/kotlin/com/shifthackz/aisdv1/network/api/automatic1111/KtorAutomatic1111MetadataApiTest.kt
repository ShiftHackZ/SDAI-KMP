package com.shifthackz.aisdv1.network.api.automatic1111

import com.shifthackz.aisdv1.network.auth.BasicHttpAuthorization
import com.shifthackz.aisdv1.network.model.ServerConfigurationRaw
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
import java.util.Base64
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies self-hosted metadata requests at the Ktor transport boundary.
 *
 * @author Dmitriy Moroz
 */
class KtorAutomatic1111MetadataApiTest {
    @Test
    fun `given an authenticated reverse proxy, model sampler and module catalogs are loaded, expected path prefix and metadata preserved`() =
        runTest {
            // Given
            val authorization = BasicHttpAuthorization("tester", "fixture")
            val engine = metadataEngine(
                "sd-models" to """[{"title":"Landscape","model_name":"landscape","filename":"models/landscape.safetensors"}]""",
                "samplers" to """[{"name":"Euler a","aliases":["euler_a"],"options":{"scheduler":"karras"}}]""",
                "sd-modules" to """[{"model_name":"Detail VAE","filename":"vae/detail.safetensors"}]""",
            )

            // When
            HttpClient(engine) { expectSuccess = true }.use { client ->
                val api = KtorAutomatic1111MetadataApi(client)
                val model = api.fetchModels(BASE_URL, authorization).single()
                val sampler = api.fetchSamplers(BASE_URL, authorization).single()
                val module = api.fetchForgeModules(BASE_URL, authorization).single()

                // Then
                assertEquals("landscape", model.modelName)
                assertEquals("models/landscape.safetensors", model.filename)
                assertEquals(listOf("euler_a"), sampler.aliases)
                assertEquals("karras", sampler.options?.get("scheduler"))
                assertEquals("Detail VAE", module.modelName)
                assertEquals("vae/detail.safetensors", module.filename)
            }
            assertEquals(
                listOf("sd-models", "samplers", "sd-modules").map { "$PREFIX$it" },
                engine.requestHistory.map { it.url.encodedPath })
            val auth = Base64.getEncoder().encodeToString("tester:fixture".encodeToByteArray())
            assertTrue(engine.requestHistory.all { it.method == HttpMethod.Get && it.headers[HttpHeaders.Authorization] == "Basic $auth" })
        }

    @Test
    fun `given an anonymous provider, embeddings and hypernetworks are loaded, expected available identifiers and no authorization header`() =
        runTest {
            // Given
            val engine = metadataEngine(
                "embeddings" to """{"loaded":{"ink":{"step":250}},"skipped":{"unused":{}}}""",
                "hypernetworks" to """[{"name":"Linework","path":"hypernetworks/linework.pt"}]""",
            )

            // When
            val (embeddings, hypernetworks) = HttpClient(engine).use { client ->
                val api = KtorAutomatic1111MetadataApi(client)
                api.fetchEmbeddings(BASE_URL, null) to api.fetchHyperNetworks(BASE_URL, null)
            }

            // Then
            assertEquals(setOf("ink"), embeddings.loadedKeys)
            assertEquals("Linework", hypernetworks.single().name)
            assertEquals("hypernetworks/linework.pt", hypernetworks.single().path)
            assertEquals(2, engine.requestHistory.size)
            engine.requestHistory.forEach { assertNull(it.headers[HttpHeaders.Authorization]) }
        }

    @Test
    fun `given a provider with extension metadata, scripts and extension manifests are read, expected per form names and availability flags`() =
        runTest {
            // Given
            val engine = metadataEngine(
                "scripts" to """{"txt2img":["ADetailer"],"img2img":["ControlNet"]}""",
                "script-info" to """[{"name":"ADetailer","is_alwayson":true,"is_img2img":false}]""",
                "extensions" to """[{"name":"adetailer","enabled":true}]""",
            )

            // When
            val (scripts, info, extensions) = HttpClient(engine).use { client ->
                val api = KtorAutomatic1111MetadataApi(client)
                Triple(
                    api.fetchScripts(BASE_URL, null),
                    api.fetchScriptInfo(BASE_URL, null),
                    api.fetchExtensions(BASE_URL, null)
                )
            }

            // Then
            assertEquals(listOf("ADetailer"), scripts.txt2img)
            assertEquals(listOf("ControlNet"), scripts.img2img)
            assertEquals("ADetailer", info.single().name)
            assertTrue(info.single().isAlwaysOn)
            assertEquals("adetailer", extensions.single().name)
            assertTrue(extensions.single().enabled)
        }

    @Test
    fun `given an existing checkpoint, configuration is read and a replacement is submitted, expected options GET then POST with the selected checkpoint`() =
        runTest {
            // Given
            val engine =
                metadataEngine("options" to """{"sd_model_checkpoint":"old.safetensors"}""")
            val next = ServerConfigurationRaw(sdModelCheckpoint = "new.safetensors")

            // When
            val previous = HttpClient(engine).use { client ->
                val api = KtorAutomatic1111MetadataApi(client)
                api.fetchConfiguration(BASE_URL, null)
                    .also { api.updateConfiguration(BASE_URL, null, next) }
            }

            // Then
            assertEquals("old.safetensors", previous.sdModelCheckpoint)
            assertEquals(
                listOf(HttpMethod.Get, HttpMethod.Post),
                engine.requestHistory.map { it.method })
            assertTrue(engine.requestHistory.all { it.url.encodedPath == "${PREFIX}options" })
            val body = engine.requestHistory.last().body as TextContent
            val fields = Json.parseToJsonElement(body.text).jsonObject
            assertEquals(
                "new.safetensors",
                fields.getValue("sd_model_checkpoint").jsonPrimitive.content
            )
        }

    @Test
    fun `given a protected checkpoint catalog, authorization is rejected, expected HTTP failure propagated to the caller`() =
        runTest {
            // Given
            val engine = MockEngine { respond("", status = HttpStatusCode.Unauthorized) }

            // When
            val failure = HttpClient(engine) { expectSuccess = true }.use { client ->
                runCatching {
                    KtorAutomatic1111MetadataApi(client).fetchModels(
                        BASE_URL,
                        null
                    )
                }.exceptionOrNull()
            }

            // Then
            assertTrue(failure is ClientRequestException)
            assertEquals(
                HttpStatusCode.Unauthorized,
                (failure as ClientRequestException).response.status
            )
            assertEquals("${PREFIX}sd-models", engine.requestHistory.single().url.encodedPath)
        }

    /**
     * Returns provider metadata for the requested endpoint behind the fixture reverse proxy.
     *
     * @param responses Endpoint suffixes and the wire response for each expected request.
     * @author Dmitriy Moroz
     */
    private fun metadataEngine(vararg responses: Pair<String, String>): MockEngine {
        val byEndpoint = responses.toMap()
        return MockEngine { request ->
            val endpoint = request.url.encodedPath.removePrefix(PREFIX)
            respond(
                byEndpoint.getValue(endpoint),
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }
    }

    private companion object {
        const val BASE_URL = "https://diffusion.example.com/studio"
        const val PREFIX = "/studio/sdapi/v1/"
    }
}
