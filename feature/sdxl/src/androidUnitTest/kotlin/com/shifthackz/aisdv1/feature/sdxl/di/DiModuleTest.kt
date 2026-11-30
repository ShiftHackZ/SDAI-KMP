package com.shifthackz.aisdv1.feature.sdxl.di

import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.domain.feature.sdxl.StableDiffusionCpp
import com.shifthackz.aisdv1.feature.sdxl.AndroidStableDiffusionCppRuntime
import com.shifthackz.aisdv1.feature.sdxl.EsrganInferenceEngine
import com.shifthackz.aisdv1.feature.sdxl.StableDiffusionCppImpl
import com.shifthackz.aisdv1.feature.sdxl.StableDiffusionCppInferenceEngine
import com.shifthackz.aisdv1.feature.sdxl.runtime.StableDiffusionCppRuntime
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given InferenceSdxlModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = sdxlInferenceModule()
        val expectedTypes = setOf(
            NativeInferenceEngine::class,
            StableDiffusionCppRuntime::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidStableDiffusionCppRuntime::class,
            StableDiffusionCppInferenceEngine::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given ESRGAN inference module, Koin declares its bindings, expected only the upscaler engine keys`() {
        // Given
        val module = sdxlInferenceModule(isUpscaler = true)
        val expectedTypes = setOf(NativeInferenceEngine::class, EsrganInferenceEngine::class)

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(EsrganInferenceEngine::class)

        // Then
        assertEquals(expectedTypes, types)
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }

    @Test
    fun `given SdxlModule android, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = sdxlModule
        val expectedTypes = setOf(
            StableDiffusionCppRuntime::class,
            StableDiffusionCpp::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            AndroidStableDiffusionCppRuntime::class,
            StableDiffusionCppImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
