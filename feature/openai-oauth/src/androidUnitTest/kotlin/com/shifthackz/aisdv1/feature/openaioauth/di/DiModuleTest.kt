package com.shifthackz.aisdv1.feature.openaioauth.di

import com.shifthackz.aisdv1.feature.openaioauth.auth.OAuthSessionManager
import com.shifthackz.aisdv1.feature.openaioauth.storage.SessionStore
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given SessionModule android, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = platformSessionModule()
        val expectedTypes = setOf(
            SessionStore::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given OpenAiOAuthModule, Koin declares its bindings, expected declared lookup types`() {
        // Given
        val module = openAiOAuthModule
        val expectedTypes = setOf(
            OAuthSessionManager::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys()

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
