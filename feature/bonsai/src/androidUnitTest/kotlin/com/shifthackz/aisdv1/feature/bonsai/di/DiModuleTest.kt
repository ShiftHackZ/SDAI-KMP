package com.shifthackz.aisdv1.feature.bonsai.di

import com.shifthackz.aisdv1.domain.feature.bonsai.BonsaiDiffusion
import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.feature.bonsai.BonsaiDiffusionImpl
import com.shifthackz.aisdv1.feature.bonsai.BonsaiInferenceEngine
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given BonsaiModule android, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = bonsaiModule
        val expectedTypes = setOf(
            BonsaiDiffusion::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            BonsaiDiffusionImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given InferenceBonsaiModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = bonsaiInferenceModule()
        val expectedTypes = setOf(
            NativeInferenceEngine::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            BonsaiInferenceEngine::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
