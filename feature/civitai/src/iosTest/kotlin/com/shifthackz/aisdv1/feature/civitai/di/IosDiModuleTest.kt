package com.shifthackz.aisdv1.feature.civitai.di

import com.shifthackz.aisdv1.domain.gateway.CivitaiOAuthBrowser
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given CivitaiPlatformModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = civitaiPlatformModule
        val expectedTypes = setOf(
            CivitaiOAuthBrowser::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
