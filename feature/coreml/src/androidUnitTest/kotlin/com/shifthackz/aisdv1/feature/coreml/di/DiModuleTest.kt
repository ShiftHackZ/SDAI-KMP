package com.shifthackz.aisdv1.feature.coreml.di

import com.shifthackz.aisdv1.domain.feature.coreml.CoreMlDiffusion
import com.shifthackz.aisdv1.feature.coreml.CoreMlDiffusionImpl
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given CoreMlModule android, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = coreMlModule
        val expectedTypes = setOf(
            CoreMlDiffusion::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            CoreMlDiffusionImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
