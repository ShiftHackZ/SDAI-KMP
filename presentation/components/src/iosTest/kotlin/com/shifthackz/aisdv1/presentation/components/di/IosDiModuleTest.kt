package com.shifthackz.aisdv1.presentation.components.di

import com.shifthackz.aisdv1.presentation.components.core.GenerationPlatformServices
import com.shifthackz.aisdv1.presentation.components.platform.StorageUsageFileSystem
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given ComponentsIosModule Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = componentsIosModule
        val expectedTypes = setOf(
            GenerationPlatformServices::class,
            StorageUsageFileSystem::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
