package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.core.validation.ValidationResult
import com.shifthackz.aisdv1.core.validation.url.UrlValidator
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.EasyDiffusionTimeoutFailure
import com.shifthackz.aisdv1.domain.entity.HuggingFaceModel
import com.shifthackz.aisdv1.domain.entity.OpenAiCompatibleConnection
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.domain.feature.auth.AuthorizationCredentials
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.verify
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers provider connection routing and validation through the settings screen's setup intents.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerSetupConnectionTest {
    @Test
    fun `given a self hosted A1111 installation, Basic Auth and the endpoint are edited, expected connection receives the current fields`() =
        runTest {
            // Given
            val url = "https://images.example.test/a1111"
            val credentials = AuthorizationCredentials.HttpBasic("operator", "test-password")
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.automatic1111(url, false, credentials) } returns Result.success(
                    Unit
                )
                fixture.selectProvider(ServerSource.AUTOMATIC1111)

                // When
                with(fixture.model) {
                    processIntent(ServerSetupIntent.UpdateServerUrl(url))
                    processIntent(ServerSetupIntent.UpdateAuthType(ServerSetupState.AuthType.HTTP_BASIC))
                    processIntent(ServerSetupIntent.UpdateLogin("operator"))
                    processIntent(ServerSetupIntent.UpdatePassword("test-password"))
                    processIntent(ServerSetupIntent.UpdatePasswordVisibility(visible = false))
                }
                fixture.submitConnection()

                // Then
                assertTrue(fixture.model.state.value.passwordVisible)
                coVerify(exactly = 1) { fixture.automatic1111(url, false, credentials) }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given separate SwarmUI and A1111 endpoints, an anonymous SwarmUI form is saved, expected only the SwarmUI endpoint used`() =
        runTest {
            // Given
            val url = "https://images.example.test/swarm"
            val configuration = Configuration(serverUrl = "https://images.example.test/a1111")
            ServerSetupConnectionFixture(this, configuration).use { fixture ->
                coEvery {
                    fixture.swarm(
                        url,
                        AuthorizationCredentials.None
                    )
                } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.SWARM_UI)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateSwarmUiUrl(url))
                fixture.submitConnection()

                // Then
                coVerify(exactly = 1) { fixture.swarm(url, AuthorizationCredentials.None) }
                coVerify(exactly = 0) { fixture.automatic1111(any(), any(), any()) }
                assertEquals(configuration.serverUrl, fixture.model.state.value.serverUrl)
                fixture.assertConnected()
            }
        }

    @Test
    fun `given protected SwarmUI credentials are unavailable, Connect is pressed, expected the draft retained and connection blocked`() =
        runTest {
            // Given
            val issue = AuthorizationStorageFailure.Reason.UNAVAILABLE
            val configuration = Configuration(
                source = ServerSource.SWARM_UI,
                authorizationStorageFailure = issue,
            )
            val url = "https://images.example.test/swarm"
            ServerSetupConnectionFixture(this, configuration).use { fixture ->
                fixture.selectProvider(ServerSource.SWARM_UI)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateSwarmUiUrl(url))
                fixture.submitConnection()

                // Then
                assertEquals(issue, fixture.model.state.value.authorizationStorageFailure)
                assertEquals(url, fixture.model.state.value.swarmUiUrl)
                assertEquals(ServerSetupState.Modal.None, fixture.model.state.value.modal)
                coVerify(exactly = 0) { fixture.swarm(any(), any()) }
                verify(exactly = 0) { fixture.router.navigateToPostSetupConfigLoader() }
            }
        }

    @Test
    fun `given a rejected A1111 endpoint, a corrected URL is entered, expected inline error cleared before retry`() =
        runTest {
            // Given
            val corrected = "https://images.example.test/a1111"
            ServerSetupConnectionFixture(this).use { fixture ->
                every { fixture.urlValidator("ftp://images.example.test") } returns ValidationResult(
                    isValid = false,
                    validationError = UrlValidator.Error.BadScheme,
                )
                coEvery {
                    fixture.automatic1111(
                        corrected,
                        false,
                        AuthorizationCredentials.None
                    )
                } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.AUTOMATIC1111)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateServerUrl("ftp://images.example.test"))
                fixture.submitConnection()
                val originalError = fixture.model.state.value.serverUrlValidationError
                fixture.model.processIntent(ServerSetupIntent.UpdateServerUrl(corrected))
                val correctedError = fixture.model.state.value.serverUrlValidationError
                fixture.submitConnection()

                // Then
                assertEquals(ServerSetupState.ValidationError.InvalidScheme, originalError)
                assertNull(correctedError)
                coVerify(exactly = 1) { fixture.automatic1111(any(), any(), any()) }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given Easy Diffusion has a slow server, readiness lookup times out, expected localized error and the endpoint draft retained`() =
        runTest {
            // Given
            val endpoint = "https://images.example.test/easy"
            val failure = EasyDiffusionTimeoutFailure(IOException("Readiness request timed out"))
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.easyDiffusion(endpoint) } returns Result.failure(failure)
                fixture.selectProvider(ServerSource.EASY_DIFFUSION)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateEasyDiffusionUrl(endpoint))
                fixture.submitConnection()

                // Then
                assertEquals(endpoint, fixture.model.state.value.easyDiffusionUrl)
                assertEquals(
                    ServerSetupState.Modal.Error(Localization.string("easy_diffusion_timeout")),
                    fixture.model.state.value.modal,
                )
                assertEquals(listOf(failure), fixture.errors)
                verify(exactly = 0) { fixture.router.navigateToPostSetupConfigLoader() }
            }
        }

    @Test
    fun `given Horde has a prior private key, anonymous operation is selected, expected the default key used`() =
        runTest {
            // Given
            val configuration = Configuration(hordeApiKey = "previous-test-key")
            ServerSetupConnectionFixture(this, configuration).use { fixture ->
                coEvery { fixture.horde(HORDE_DEFAULT_API_KEY) } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.HORDE)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateHordeDefaultApiKey(true))
                fixture.submitConnection()

                // Then
                assertTrue(fixture.model.state.value.hordeDefaultApiKey)
                coVerify(exactly = 1) { fixture.horde(HORDE_DEFAULT_API_KEY) }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given Horde is set to anonymous, a private key is entered, expected default cleared and private key submitted`() =
        runTest {
            // Given
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.horde("private-test-key") } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.HORDE)
                fixture.model.processIntent(ServerSetupIntent.UpdateHordeDefaultApiKey(true))

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateHordeApiKey("private-test-key"))
                fixture.submitConnection()

                // Then
                assertFalse(fixture.model.state.value.hordeDefaultApiKey)
                coVerify(exactly = 1) { fixture.horde("private-test-key") }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given Hugging Face supports multiple models, token and model are changed, expected both selections forwarded`() =
        runTest {
            // Given
            val alternativeModel = HuggingFaceModel.supportedHfInferenceTextToImageModels
                .map(HuggingFaceModel::alias)
                .first { it != HuggingFaceModel.default.alias }
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery {
                    fixture.huggingFace(
                        "hf-test-key",
                        alternativeModel
                    )
                } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.HUGGING_FACE)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateHuggingFaceApiKey("hf-test-key"))
                fixture.model.processIntent(
                    ServerSetupIntent.UpdateHuggingFaceModel(
                        alternativeModel
                    )
                )
                fixture.submitConnection()

                // Then
                coVerify(exactly = 1) { fixture.huggingFace("hf-test-key", alternativeModel) }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given official OpenAI has an empty key, Connect is pressed and a key is later entered, expected validation first and successful retry`() =
        runTest {
            // Given
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.openAi("openai-test-key") } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.OPEN_AI)

                // When
                fixture.submitConnection()
                val emptyKeyError = fixture.model.state.value.openAiApiKeyValidationError
                fixture.model.processIntent(ServerSetupIntent.UpdateOpenAiApiKey("openai-test-key"))
                val correctedKeyError = fixture.model.state.value.openAiApiKeyValidationError
                fixture.submitConnection()

                // Then
                assertEquals(ServerSetupState.ValidationError.EmptyField, emptyKeyError)
                assertNull(correctedKeyError)
                coVerify(exactly = 1) { fixture.openAi(any()) }
                coVerify(exactly = 0) { fixture.compatible(any(), any()) }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given a compatible server verifies its API, discovery completes, expected the loader opened without a confirmation dialog`() =
        runTest {
            // Given
            val endpoint = "https://images.example.test/api/v1"
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery {
                    fixture.compatible(
                        endpoint,
                        "compatible-test-key"
                    )
                } returns Result.success(
                    OpenAiCompatibleConnection.REACHABLE,
                )
                fixture.selectProvider(ServerSource.OPEN_AI_COMPATIBLE)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateOpenAiCompatibleUrl(endpoint))
                fixture.model.processIntent(ServerSetupIntent.UpdateOpenAiCompatibleApiKey("compatible-test-key"))
                fixture.submitConnection()

                // Then
                coVerify(exactly = 1) { fixture.compatible(endpoint, "compatible-test-key") }
                coVerify(exactly = 0) { fixture.openAi(any()) }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given Stability AI setup, a new service key is saved, expected the Stability connector receives the new key`() =
        runTest {
            // Given
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.stability("stability-test-key") } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.STABILITY_AI)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateStabilityAiApiKey("stability-test-key"))
                fixture.submitConnection()

                // Then
                coVerify(exactly = 1) { fixture.stability("stability-test-key") }
                fixture.assertConnected()
            }
        }

    @Test
    fun `given Fal AI rejects a credential, connection returns a failure, expected progress replaced by the provider error`() =
        runTest {
            // Given
            val failure = IOException("Key rejected")
            val response = CompletableDeferred<Result<Unit>>()
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.fal("fal-test-key") } coAnswers { response.await() }
                fixture.selectProvider(ServerSource.FAL_AI)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateFalAiApiKey("fal-test-key"))
                fixture.submitConnection()
                val progress = fixture.model.state.value.modal
                response.complete(Result.failure(failure))
                runCurrent()

                // Then
                assertEquals(ServerSetupState.Modal.Communicating, progress)
                assertEquals(
                    ServerSetupState.Modal.Error("Key rejected"),
                    fixture.model.state.value.modal
                )
                assertEquals(listOf(failure), fixture.errors)
                verify(exactly = 0) { fixture.router.navigateToPostSetupConfigLoader() }
                verify(exactly = 0) { fixture.preferences.forceSetupAfterUpdate = false }
            }
        }

    @Test
    fun `given ArliAI setup, a candidate credential is saved, expected only the ArliAI connector called`() =
        runTest {
            // Given
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.arli("arli-test-key") } returns Result.success(Unit)
                fixture.selectProvider(ServerSource.ARLI_AI)

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateArliAiApiKey("arli-test-key"))
                fixture.submitConnection()

                // Then
                coVerify(exactly = 1) { fixture.arli("arli-test-key") }
                coVerify(exactly = 0) { fixture.fal(any()) }
                fixture.assertConnected()
            }
        }

    /**
     * Checks the connection's visible completion and the preference/navigation transitions.
     *
     * @author Dmitriy Moroz
     */
    private fun ServerSetupConnectionFixture.assertConnected() {
        assertEquals(ServerSetupState.Modal.None, model.state.value.modal)
        assertTrue(errors.isEmpty())
        verify(exactly = 1) { preferences.forceSetupAfterUpdate = false }
        verify(exactly = 1) { router.navigateToPostSetupConfigLoader() }
    }
}
