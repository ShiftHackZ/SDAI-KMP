package com.shifthackz.aisdv1.presentation.app.di

import com.shifthackz.aisdv1.domain.feature.sdxl.StableDiffusionCpp
import com.shifthackz.aisdv1.presentation.components.core.GenerationPlatformServices
import com.shifthackz.aisdv1.presentation.components.platform.StorageUsageFileSystem
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.children
import kotlin.test.Test
import kotlin.test.assertTrue

class IosDiModuleTest {
    @Test
    fun `given PlatformPresentationModule ios Koin declares its bindings expected included contract types`() {
        // Given
        val module = platformPresentationModule
        val expectedTypes = setOf(
            StableDiffusionCpp::class,
            GenerationPlatformServices::class,
            StorageUsageFileSystem::class,
        )

        // When
        val types = module.children().flatMap { it.bindingTypes() }.toSet()

        // Then
        assertTrue(types.containsAll(expectedTypes), "Missing bindings: ${expectedTypes - types}")
    }
}
