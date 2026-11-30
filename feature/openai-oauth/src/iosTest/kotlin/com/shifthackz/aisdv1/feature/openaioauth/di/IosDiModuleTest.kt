package com.shifthackz.aisdv1.feature.openaioauth.di

import com.shifthackz.aisdv1.feature.openaioauth.storage.SessionStore
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given SessionModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = platformSessionModule()
        val expectedTypes = setOf(
            SessionStore::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
