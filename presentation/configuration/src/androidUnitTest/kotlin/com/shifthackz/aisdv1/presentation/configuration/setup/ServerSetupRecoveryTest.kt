package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.HuggingFaceModel
import com.shifthackz.aisdv1.domain.feature.auth.AuthorizationCredentials
import io.mockk.coEvery
import io.mockk.coVerify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Checks setup recovery from local configuration and credential-storage failures.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerSetupRecoveryTest {
    @Test
    fun `given saved setup could not be read, the view model initializes, expected loading finishes with the configured error`() =
        runTest {
            // Given
            val failure = IOException("Configuration could not be read")
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.loadConfiguration() } throws failure

                // When
                runCurrent()

                // Then
                val state = fixture.model.state.value
                assertFalse(state.loadingConfiguration)
                assertEquals(ServerSetupState.Modal.Error(failure.message.orEmpty()), state.modal)
                assertEquals(listOf(failure), fixture.errors)
            }
        }

    @Test
    fun `given saved setup read fails without details, the view model initializes, expected a useful fallback error`() =
        runTest {
            // Given
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.loadConfiguration() } throws IOException()

                // When
                runCurrent()

                // Then
                val state = fixture.model.state.value
                assertFalse(state.loadingConfiguration)
                assertEquals(
                    ServerSetupState.Modal.Error("Unable to load configuration"),
                    state.modal
                )
            }
        }

    @Test
    fun `given the provider catalog request fails during startup, configuration opens, expected built in Hugging Face choices and reported catalog failure`() =
        runTest {
            // Given
            val failure = IOException("Provider catalog offline")
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.fetchHuggingFaceModels() } throws failure

                // When
                runCurrent()

                // Then
                val state = fixture.model.state.value
                assertFalse(state.loadingConfiguration)
                assertEquals(ServerSetupState.Modal.None, state.modal)
                assertEquals(HuggingFaceModel.default.alias, state.huggingFaceModel)
                assertTrue(state.huggingFaceModels.containsAll(HuggingFaceModel.supportedHfInferenceTextToImageAliases))
                assertTrue(fixture.errors.single() is IOException)
                assertEquals(failure.message, fixture.errors.single().message)
            }
        }

    @Test
    fun `given setup credential storage was unavailable, retry restores the saved login, expected edited endpoint preserved and failure cleared`() =
        runTest {
            // Given
            val original =
                Configuration(authorizationStorageFailure = AuthorizationStorageFailure.Reason.UNAVAILABLE)
            val restored = original.copy(
                authorizationStorageFailure = null,
                authCredentials = AuthorizationCredentials.HttpBasic("operator", "test-value"),
            )
            val editedUrl = "https://images.example.test/a1111"
            ServerSetupConnectionFixture(this, original).use { fixture ->
                runCurrent()
                coEvery { fixture.loadConfiguration() } returns restored

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateServerUrl(editedUrl))
                fixture.model.processIntent(ServerSetupIntent.RetryAuthorizationStorage)
                runCurrent()

                // Then
                val state = fixture.model.state.value
                assertEquals(editedUrl, state.serverUrl)
                assertEquals(ServerSetupState.AuthType.HTTP_BASIC, state.authType)
                assertEquals("operator", state.login)
                assertEquals("test-value", state.password)
                assertNull(state.authorizationStorageFailure)
                assertFalse(state.isAuthorizationStorageBusy)
                coVerify(exactly = 1) { fixture.retryAuthorizationStorage() }
                coVerify(exactly = 0) { fixture.resetAuthorizationCredentials() }
            }
        }

    @Test
    fun `given a storage retry is already running, the user retries again, expected one recovery request with the latest failure retained`() =
        runTest {
            // Given
            val original =
                Configuration(authorizationStorageFailure = AuthorizationStorageFailure.Reason.UNAVAILABLE)
            val retry = CompletableDeferred<Unit>()
            ServerSetupConnectionFixture(this, original).use { fixture ->
                runCurrent()
                coEvery { fixture.retryAuthorizationStorage() } coAnswers { retry.await() }
                val remainingIssue = AuthorizationStorageFailure.Reason.UNREADABLE
                coEvery { fixture.loadConfiguration() } returns original.copy(
                    authorizationStorageFailure = remainingIssue
                )

                // When
                fixture.model.processIntent(ServerSetupIntent.RetryAuthorizationStorage)
                runCurrent()
                val isBusy = fixture.model.state.value.isAuthorizationStorageBusy
                fixture.model.processIntent(ServerSetupIntent.RetryAuthorizationStorage)
                retry.complete(Unit)
                runCurrent()

                // Then
                assertTrue(isBusy)
                assertFalse(fixture.model.state.value.isAuthorizationStorageBusy)
                assertEquals(remainingIssue, fixture.model.state.value.authorizationStorageFailure)
                coVerify(exactly = 1) { fixture.retryAuthorizationStorage() }
            }
        }

    @Test
    fun `given credentials cannot be read, recovery raises a categorized failure, expected the new category and controls available again`() =
        runTest {
            // Given
            val original =
                Configuration(authorizationStorageFailure = AuthorizationStorageFailure.Reason.UNREADABLE)
            val next = AuthorizationStorageFailure(AuthorizationStorageFailure.Reason.PERSISTENCE)
            ServerSetupConnectionFixture(this, original).use { fixture ->
                runCurrent()
                coEvery { fixture.retryAuthorizationStorage() } throws next

                // When
                fixture.model.processIntent(ServerSetupIntent.RetryAuthorizationStorage)
                runCurrent()

                // Then
                assertFalse(fixture.model.state.value.isAuthorizationStorageBusy)
                assertEquals(next.reason, fixture.model.state.value.authorizationStorageFailure)
                coVerify(exactly = 1) { fixture.loadConfiguration() }
            }
        }

    @Test
    fun `given credential reset was requested then canceled, a delayed confirmation arrives, expected no reset and the failure remains`() =
        runTest {
            // Given
            val reason = AuthorizationStorageFailure.Reason.UNREADABLE
            val original = Configuration(authorizationStorageFailure = reason)
            ServerSetupConnectionFixture(this, original).use { fixture ->
                runCurrent()

                // When
                fixture.model.processIntent(ServerSetupIntent.RequestAuthorizationReset)
                val wasVisible = fixture.model.state.value.isAuthorizationResetConfirmationVisible
                fixture.model.processIntent(ServerSetupIntent.CancelAuthorizationReset)
                fixture.model.processIntent(ServerSetupIntent.ConfirmAuthorizationReset)
                runCurrent()

                // Then
                assertTrue(wasVisible)
                assertFalse(fixture.model.state.value.isAuthorizationResetConfirmationVisible)
                assertEquals(reason, fixture.model.state.value.authorizationStorageFailure)
                coVerify(exactly = 0) { fixture.resetAuthorizationCredentials() }
            }
        }

    @Test
    fun `given protected credentials require user reset, the explicit confirmation is accepted, expected anonymous setup after one reset`() =
        runTest {
            // Given
            val original =
                Configuration(authorizationStorageFailure = AuthorizationStorageFailure.Reason.UNREADABLE)
            ServerSetupConnectionFixture(this, original).use { fixture ->
                runCurrent()
                coEvery { fixture.loadConfiguration() } returns Configuration()

                // When
                fixture.model.processIntent(ServerSetupIntent.RequestAuthorizationReset)
                fixture.model.processIntent(ServerSetupIntent.ConfirmAuthorizationReset)
                runCurrent()

                // Then
                val state = fixture.model.state.value
                assertNull(state.authorizationStorageFailure)
                assertEquals(ServerSetupState.AuthType.ANONYMOUS, state.authType)
                assertFalse(state.isAuthorizationResetConfirmationVisible)
                coVerify(exactly = 1) { fixture.resetAuthorizationCredentials() }
                coVerify(exactly = 0) { fixture.retryAuthorizationStorage() }
            }
        }
}
