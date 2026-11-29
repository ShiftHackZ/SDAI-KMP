package com.shifthackz.aisdv1.feature.auth

import com.shifthackz.aisdv1.core.common.schedulers.DispatchersProvider
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure
import com.shifthackz.aisdv1.domain.entity.AuthorizationStorageFailure.Reason
import com.shifthackz.aisdv1.domain.feature.auth.AuthorizationCredentials
import com.shifthackz.aisdv1.domain.preference.ConfigurationStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises the production credential transaction owner against controllable persistence failures.
 *
 * @author Dmitriy Moroz
 */
class AuthorizationStoreImplTest {
    private val installed = AuthorizationCredentials.HttpBasic("first-user", "first-password")
    private val replacement = AuthorizationCredentials.HttpBasic("next-user", "next-password")
    private val provider = MemoryAuthorizationProvider()
    private var commitId = ""
    private val configuration = mockk<ConfigurationStore> {
        every { getAuthorizationCommitId() } answers { commitId }
    }
    private val dispatchers = object : DispatchersProvider {
        override val io = Dispatchers.Unconfined
        override val ui = Dispatchers.Unconfined
        override val immediate = Dispatchers.Unconfined
    }

    @Test
    fun `given empty protected storage, anonymous access is read and credentials are then committed, expected one lazy open and durable replacement`() =
        runBlocking {
            // Given
            val owner = newOwner()
            assertEquals(0, provider.opens)

            // When
            val empty = owner.getAuthorizationCredentials()
            owner.storeAuthorizationCredentials(installed) { commitId = it }
            val stored = owner.getAuthorizationCredentials()

            // Then
            assertEquals(AuthorizationCredentials.None, empty)
            assertEquals(installed, stored)
            assertEquals(1, provider.opens)
            assertTrue(commitId.isNotBlank())
        }

    @Test
    fun `given installed credentials, configuration replacement fails before committing, expected previous credentials recovered on reopen`() =
        runBlocking {
            // Given
            val owner = newOwner()
            owner.storeAuthorizationCredentials(installed) { commitId = it }
            val previousId = commitId

            // When
            val failure = runCatching {
                owner.storeAuthorizationCredentials(replacement) { error("Configuration write failed") }
            }.exceptionOrNull()
            val recovered = newOwner().getAuthorizationCredentials()

            // Then
            assertEquals(Reason.PERSISTENCE, (failure as AuthorizationStorageFailure).reason)
            assertEquals(previousId, commitId)
            assertEquals(installed, recovered)
        }

    @Test
    fun `given a staged credential update, configuration commits but promotion is interrupted, expected new credentials recovered on reopen`() =
        runBlocking {
            // Given
            val owner = newOwner()
            owner.storeAuthorizationCredentials(installed) { commitId = it }
            val previousId = commitId

            // When
            val failure = runCatching {
                owner.storeAuthorizationCredentials(replacement) {
                    commitId = it
                    provider.store.shouldFailNextWrite = true
                }
            }.exceptionOrNull()
            val recovered = newOwner().getAuthorizationCredentials()

            // Then
            assertEquals(Reason.PERSISTENCE, (failure as AuthorizationStorageFailure).reason)
            assertTrue(commitId != previousId)
            assertEquals(replacement, recovered)
        }

    @Test
    fun `given a staged credential update, the committing coroutine is cancelled, expected cancellation and unchanged installed credentials`() =
        runBlocking {
            // Given
            val owner = newOwner()
            owner.storeAuthorizationCredentials(installed) { commitId = it }
            val cancellation = CancellationException("Interrupted configuration write")

            // When
            val failure = runCatching {
                owner.storeAuthorizationCredentials(replacement) { throw cancellation }
            }.exceptionOrNull()
            val recovered = newOwner().getAuthorizationCredentials()

            // Then
            assertSame(cancellation, failure)
            assertEquals(installed, recovered)
        }

    @Test
    fun `given protected storage is temporarily unavailable, access is retried after the failure clears, expected credentials readable`() =
        runBlocking {
            // Given
            newOwner().storeAuthorizationCredentials(installed) { commitId = it }
            val owner = newOwner()
            provider.shouldFailNextOpen = true

            // When
            val failure = runCatching { owner.getAuthorizationCredentials() }.exceptionOrNull()
            val recovered = owner.getAuthorizationCredentials()

            // Then
            assertEquals(Reason.UNAVAILABLE, (failure as AuthorizationStorageFailure).reason)
            assertEquals(installed, recovered)
        }

    @Test
    fun `given installed credentials, explicit reset opens fresh protected storage, expected prior credentials removed`() =
        runBlocking {
            // Given
            val owner = newOwner()
            owner.storeAuthorizationCredentials(installed) { commitId = it }

            // When
            owner.resetAuthorizationCredentials()
            val current = owner.getAuthorizationCredentials()

            // Then
            assertEquals(AuthorizationCredentials.None, current)
            assertEquals(1, provider.opens)
        }

    private fun newOwner() = AuthorizationStoreImpl(provider, dispatchers, configuration)

    private class MemoryAuthorizationProvider : AuthorizationKeyValueStoreProvider {
        var store = MemoryAuthorizationStore()
            private set
        var opens = 0
            private set
        var shouldFailNextOpen = false

        override fun getAuthorizationStore(): AuthorizationKeyValueStore {
            opens++
            if (shouldFailNextOpen) {
                shouldFailNextOpen = false
                error("Protected storage unavailable")
            }
            return store
        }

        override fun resetAuthorizationStore(): AuthorizationKeyValueStore =
            MemoryAuthorizationStore().also { store = it }
    }

    private class MemoryAuthorizationStore : AuthorizationKeyValueStore {
        private val contents = mutableMapOf<String, String>()
        var shouldFailNextWrite = false

        override fun getString(key: String): String? = contents[key]

        override fun putStrings(values: Map<String, String?>) {
            if (shouldFailNextWrite) {
                shouldFailNextWrite = false
                error("Protected storage write failed")
            }
            values.forEach { (key, value) ->
                if (value == null) contents.remove(key) else contents[key] = value
            }
        }
    }
}
