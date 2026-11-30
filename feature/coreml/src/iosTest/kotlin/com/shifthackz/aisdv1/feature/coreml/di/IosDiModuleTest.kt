package com.shifthackz.aisdv1.feature.coreml.di

import com.shifthackz.aisdv1.domain.feature.coreml.CoreMlDiffusion
import com.shifthackz.aisdv1.feature.coreml.CoreMlDiffusionImpl
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given CoreMlModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = coreMlModule
        val expectedTypes = setOf(
            CoreMlDiffusion::class,
            CoreMlDiffusionImpl::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
