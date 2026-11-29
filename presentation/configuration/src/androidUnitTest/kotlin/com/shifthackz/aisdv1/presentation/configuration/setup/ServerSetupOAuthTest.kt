package com.shifthackz.aisdv1.presentation.configuration.setup

import com.shifthackz.aisdv1.domain.entity.Configuration
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthFailure
import com.shifthackz.aisdv1.domain.entity.OpenAiOAuthIdentity
import com.shifthackz.aisdv1.domain.entity.ServerSource
import com.shifthackz.aisdv1.presentation.components.model.localizedDescription
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the setup screen's token-free sign-in state and the separate provider commit action.
 *
 * @author Dmitriy Moroz
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServerSetupOAuthTest {
    private val account = OpenAiOAuthIdentity("test-account", "test-session-revision")

    @Test
    fun `given device authorization is pending, login is pressed twice and the browser requested, expected one login and the trusted URL`() =
        runTest {
            // Given
            val completed = CompletableDeferred<OpenAiOAuthIdentity>()
            ServerSetupConnectionFixture(this).use { fixture ->
                coEvery { fixture.oauth.login(any()) } coAnswers {
                    firstArg<suspend (String, String) -> Unit>()(
                        "TEST-CODE",
                        "https://untrusted.example.test"
                    )
                    completed.await()
                }
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)

                // When
                fixture.model.processIntent(ServerSetupIntent.OAuthLogin)
                fixture.model.processIntent(ServerSetupIntent.OAuthLogin)
                runCurrent()
                val pending = fixture.model.state.value
                fixture.model.processIntent(ServerSetupIntent.OAuthOpenBrowser)
                val effect = withTimeout(1_000) { fixture.model.effect.first() }
                completed.complete(account)
                runCurrent()

                // Then
                assertEquals("TEST-CODE", pending.openAiOAuthCode)
                assertTrue(pending.openAiOAuthBusy)
                assertEquals(
                    ServerSetupEffect.OpenUrl("https://auth.openai.com/codex/device"),
                    effect
                )
                assertEquals(account.accountId, fixture.model.state.value.openAiOAuthAccount)
                assertFalse(fixture.model.state.value.openAiOAuthBusy)
                assertNull(fixture.model.state.value.openAiOAuthCode)
                coVerify(exactly = 1) { fixture.oauth.login(any()) }
                coVerify(exactly = 0) { fixture.saveConfiguration(any()) }
                verify(exactly = 0) { fixture.router.navigateToPostSetupConfigLoader() }
            }
        }

    @Test
    fun `given account replacement is pending, the user switches providers and a late code arrives, expected prior account retained and transient code cleared`() =
        runTest {
            // Given
            val callback = CompletableDeferred<suspend (String, String) -> Unit>()
            val cancelled = CompletableDeferred<Unit>()
            ServerSetupConnectionFixture(this).use { fixture ->
                fixture.identities.value = account
                coEvery { fixture.oauth.login(any()) } coAnswers {
                    callback.complete(firstArg())
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled.complete(Unit)
                    }
                }
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)
                fixture.model.processIntent(ServerSetupIntent.OAuthLogin)
                runCurrent()
                callback.await().invoke("FIRST-CODE", "https://auth.openai.com/codex/device")

                // When
                fixture.model.processIntent(ServerSetupIntent.UpdateServerMode(ServerSource.OPEN_AI))
                runCurrent()
                callback.await().invoke("LATE-CODE", "https://auth.openai.com/codex/device")

                // Then
                assertTrue(cancelled.isCompleted)
                assertEquals(ServerSource.OPEN_AI, fixture.model.state.value.mode)
                assertEquals(account.accountId, fixture.model.state.value.openAiOAuthAccount)
                assertFalse(fixture.model.state.value.openAiOAuthBusy)
                assertNull(fixture.model.state.value.openAiOAuthCode)
                coVerify(exactly = 0) { fixture.oauth.logout() }
            }
        }

    @Test
    fun `given OAuth protected storage cannot save a new login, authorization completes with an error, expected warning and prior account retained`() =
        runTest {
            // Given
            val storageFailure = OpenAiOAuthFailure("STORAGE")
            ServerSetupConnectionFixture(this).use { fixture ->
                fixture.identities.value = account
                coEvery { fixture.oauth.login(any()) } throws storageFailure
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)

                // When
                fixture.model.processIntent(ServerSetupIntent.OAuthLogin)
                runCurrent()

                // Then
                val state = fixture.model.state.value
                assertTrue(state.openAiOAuthStorageError)
                assertFalse(state.openAiOAuthBusy)
                assertNull(state.openAiOAuthCode)
                assertEquals(account.accountId, state.openAiOAuthAccount)
                assertEquals(
                    ServerSetupState.Modal.Error(storageFailure.localizedDescription()),
                    state.modal
                )
                coVerify(exactly = 0) { fixture.saveConfiguration(any()) }
            }
        }

    @Test
    fun `given stored OAuth identity is temporarily unreadable, storage recovers, expected the warning clears on the retry`() =
        runTest {
            // Given
            val storageFailure = OpenAiOAuthFailure("STORAGE")
            val saved = Configuration(source = ServerSource.OPEN_AI_OAUTH)
            ServerSetupConnectionFixture(this, saved).use { fixture ->
                coEvery { fixture.oauth.currentIdentity() } throws storageFailure
                runCurrent()
                val stateWhileUnavailable = fixture.model.state.value

                // When
                coEvery { fixture.oauth.currentIdentity() } returns account
                fixture.identities.value = account
                advanceTimeBy(5_000)
                runCurrent()

                // Then
                assertTrue(stateWhileUnavailable.openAiOAuthStorageError)
                assertEquals(account.accountId, fixture.model.state.value.openAiOAuthAccount)
                assertFalse(fixture.model.state.value.openAiOAuthStorageError)
                coVerify(exactly = 2) { fixture.oauth.currentIdentity() }
            }
        }

    @Test
    fun `given a signed in OAuth account, the provider form is saved, expected the provider committed and setup completed`() =
        runTest {
            // Given
            val saved =
                Configuration(serverUrl = "https://images.example.test/a1111", demoMode = true)
            ServerSetupConnectionFixture(this, saved).use { fixture ->
                fixture.identities.value = account
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)

                // When
                fixture.submitConnection()

                // Then
                coVerify(exactly = 1) {
                    fixture.saveConfiguration(
                        saved.copy(
                            source = ServerSource.OPEN_AI_OAUTH,
                            demoMode = false
                        )
                    )
                }
                verify(exactly = 1) { fixture.router.navigateToPostSetupConfigLoader() }
                assertEquals(ServerSetupState.Modal.None, fixture.model.state.value.modal)
            }
        }

    @Test
    fun `given OAuth identity disappears after the screen observed it, Save is pressed, expected login required and no provider commit`() =
        runTest {
            // Given
            val required = OpenAiOAuthFailure("LOGIN_REQUIRED")
            ServerSetupConnectionFixture(this).use { fixture ->
                fixture.identities.value = account
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)
                coEvery { fixture.oauth.currentIdentity() } returns null

                // When
                fixture.submitConnection()

                // Then
                assertEquals(
                    ServerSetupState.Modal.Error(required.localizedDescription()),
                    fixture.model.state.value.modal
                )
                assertEquals(
                    required.category,
                    (fixture.errors.single() as OpenAiOAuthFailure).category
                )
                coVerify(exactly = 0) { fixture.saveConfiguration(any()) }
                verify(exactly = 0) { fixture.router.navigateToPostSetupConfigLoader() }
            }
        }

    @Test
    fun `given the OAuth account is signed in, logout removes the protected session, expected account and transient state cleared`() =
        runTest {
            // Given
            ServerSetupConnectionFixture(this).use { fixture ->
                fixture.identities.value = account
                coEvery { fixture.oauth.logout() } coAnswers { fixture.identities.value = null }
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)
                val previousAccount = fixture.model.state.value.openAiOAuthAccount

                // When
                fixture.model.processIntent(ServerSetupIntent.OAuthLogout)
                runCurrent()

                // Then
                assertNotNull(previousAccount)
                coVerify(exactly = 1) { fixture.oauth.logout() }
                assertNull(fixture.model.state.value.openAiOAuthAccount)
                assertNull(fixture.model.state.value.openAiOAuthCode)
                assertFalse(fixture.model.state.value.openAiOAuthBusy)
                coVerify(exactly = 0) { fixture.saveConfiguration(any()) }
            }
        }

    @Test
    fun `given OAuth credentials cannot be removed, logout is requested, expected the failure shown with account still present`() =
        runTest {
            // Given
            val storageFailure = OpenAiOAuthFailure("STORAGE")
            ServerSetupConnectionFixture(this).use { fixture ->
                fixture.identities.value = account
                coEvery { fixture.oauth.logout() } throws storageFailure
                fixture.selectProvider(ServerSource.OPEN_AI_OAUTH)

                // When
                fixture.model.processIntent(ServerSetupIntent.OAuthLogout)
                runCurrent()

                // Then
                assertEquals(account.accountId, fixture.model.state.value.openAiOAuthAccount)
                assertEquals(
                    ServerSetupState.Modal.Error(storageFailure.localizedDescription()),
                    fixture.model.state.value.modal
                )
                coVerify(exactly = 1) { fixture.oauth.logout() }
            }
        }
}
