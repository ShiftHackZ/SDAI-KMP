package com.shifthackz.aisdv1.feature.auth.di

import com.shifthackz.aisdv1.domain.feature.auth.AuthorizationStore
import com.shifthackz.aisdv1.feature.auth.AuthorizationKeyValueStoreProvider
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given AuthModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = authModule
        val expectedTypes = setOf(
            AuthorizationKeyValueStoreProvider::class,
            AuthorizationStore::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
