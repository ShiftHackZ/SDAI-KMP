package com.shifthackz.aisdv1.feature.mediapipe.di

import android.content.Context
import com.shifthackz.aisdv1.domain.feature.diffusion.NativeInferenceEngine
import com.shifthackz.aisdv1.feature.mediapipe.MediaPipeImpl
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import io.mockk.mockk
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given MediaPipeModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = mediaPipeInferenceModule(mockk<Context>())
        val expectedTypes = setOf(
            Context::class,
            NativeInferenceEngine::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            MediaPipeImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
