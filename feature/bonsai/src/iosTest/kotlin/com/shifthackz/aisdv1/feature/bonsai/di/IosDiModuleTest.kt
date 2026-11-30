package com.shifthackz.aisdv1.feature.bonsai.di

import com.shifthackz.aisdv1.domain.feature.bonsai.BonsaiDiffusion
import com.shifthackz.aisdv1.feature.bonsai.BonsaiDiffusionImpl
import com.shifthackz.aisdv1.test.di.bindingTypes
import kotlin.test.Test
import kotlin.test.assertEquals

class IosDiModuleTest {
    @Test
    fun `given BonsaiModule ios Koin declares its bindings expected declared lookup types`() {
        // Given
        val module = bonsaiModule
        val expectedTypes = setOf(
            BonsaiDiffusion::class,
            BonsaiDiffusionImpl::class,
        )

        // When
        val types = module.bindingTypes()

        // Then
        assertEquals(expectedTypes, types)
    }
}
