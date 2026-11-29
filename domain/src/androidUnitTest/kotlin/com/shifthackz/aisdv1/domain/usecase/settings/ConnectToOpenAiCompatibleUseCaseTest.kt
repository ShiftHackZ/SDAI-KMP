package com.shifthackz.aisdv1.domain.usecase.settings

import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleConnection
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.repository.OpenAiCompatibleGenerationRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Checks candidate probing, atomic provider selection and recovery for compatible image servers.
 *
 * @author Dmitriy Moroz
 */
class ConnectToOpenAiCompatibleUseCaseTest {
    private val stored = Configuration(
        source = ServerSource.AUTOMATIC1111,
        serverUrl = "https://existing.example.test",
        demoMode = true,
        openAiApiKey = "existing-test-value",
        openAiCompatibleModel = "retained-model",
    )
    private val url = "https://images.example.test/proxy/v1"
    private val repository = mockk<OpenAiCompatibleGenerationRepository>()
    private val load = mockk<GetConfigurationUseCase> {
        coEvery { this@mockk.invoke() } returns stored
    }
    private val save = mockk<SetServerConfigurationUseCase>(relaxUnitFun = true)
    private val connect = DefaultConnectToOpenAiCompatibleUseCaseImpl(repository, load, save)

    @Test
    fun `given a compatible image server with a nested API prefix, the candidate responds, expected normalized settings and other provider values retained`() =
        runTest {
            // Given
            val token = "test-bearer"
            val target = stored.copy(
                source = ServerSource.OPEN_AI_COMPATIBLE,
                demoMode = false,
                openAiCompatibleUrl = url,
                openAiCompatibleApiKey = token,
            )
            coEvery { repository.probe(url, token) } returns OpenAiCompatibleConnection.REACHABLE

            // When
            val outcome = connect(" $url/ ", " $token ")

            // Then
            assertEquals(OpenAiCompatibleConnection.REACHABLE, outcome.getOrThrow())
            coVerifyOrder {
                repository.probe(url, token)
                load()
                save(target)
            }
            coVerify(exactly = 1) { save(any()) }
        }

    @Test
    fun `given a valid image server has no discovery endpoint, setup connects without a token, expected unverified state and saved candidate`() =
        runTest {
            // Given
            val endpoint = "http://[::1]:8080/v1"
            coEvery { repository.probe(endpoint, "") } returns OpenAiCompatibleConnection.UNVERIFIED

            // When
            val outcome = connect(endpoint, " ")

            // Then
            assertEquals(OpenAiCompatibleConnection.UNVERIFIED, outcome.getOrThrow())
            coVerify(exactly = 1) {
                save(
                    stored.copy(
                        source = ServerSource.OPEN_AI_COMPATIBLE,
                        demoMode = false,
                        openAiCompatibleUrl = endpoint,
                        openAiCompatibleApiKey = "",
                    )
                )
            }
        }

    @Test
    fun `given a compatible provider needs an HTTP API prefix, a missing scheme or invalid port is entered, expected rejection before probing`() =
        runTest {
            // Given
            val candidates = listOf("", "images.example.test/v1", "http://localhost:70000/v1")

            // When
            val results = candidates.map { connect(it, "") }

            // Then
            assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
            coVerify(exactly = 0) { repository.probe(any(), any()) }
            coVerify(exactly = 0) { save(any()) }
        }

    @Test
    fun `given a compatible endpoint does not respond, setup tries to connect, expected original failure and no configuration replacement`() =
        runTest {
            // Given
            val offline = IOException("Image server is offline")
            coEvery { repository.probe(url, "") } throws offline

            // When
            val result = connect(url, "")

            // Then
            assertEquals(offline, result.exceptionOrNull())
            coVerify(exactly = 0) { load() }
            coVerify(exactly = 0) { save(any()) }
        }

    @Test
    fun `given candidate probing succeeds, saving the replacement fails, expected previous settings restored and the storage error returned`() =
        runTest {
            // Given
            val error = IOException("Could not save provider configuration")
            coEvery { repository.probe(url, "") } returns OpenAiCompatibleConnection.REACHABLE
            coEvery { save(match { it.source == ServerSource.OPEN_AI_COMPATIBLE }) } throws error

            // When
            val result = connect(url, "")

            // Then
            assertEquals(error, result.exceptionOrNull())
            coVerifyOrder {
                save(match { it.source == ServerSource.OPEN_AI_COMPATIBLE })
                save(stored)
            }
        }

    @Test
    fun `given saving a validated image provider is canceled, cancellation propagates, expected the previous configuration restored`() =
        runTest {
            // Given
            val cancellation = CancellationException("Setup canceled")
            coEvery { repository.probe(url, "") } returns OpenAiCompatibleConnection.REACHABLE
            coEvery { save(match { it.source == ServerSource.OPEN_AI_COMPATIBLE }) } throws cancellation

            // When
            val error = runCatching { connect(url, "") }.exceptionOrNull()

            // Then
            assertTrue(error is CancellationException)
            assertEquals(cancellation.message, error?.message)
            coVerify(exactly = 1) { save(stored) }
        }
}
