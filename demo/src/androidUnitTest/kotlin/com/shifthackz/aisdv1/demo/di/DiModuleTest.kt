package com.shifthackz.aisdv1.demo.di

import com.shifthackz.aisdv1.demo.ImageToImageDemoImpl
import com.shifthackz.aisdv1.demo.TextToImageDemoImpl
import com.shifthackz.aisdv1.demo.serialize.DemoDataSerializer
import com.shifthackz.aisdv1.domain.demo.ImageToImageDemo
import com.shifthackz.aisdv1.domain.demo.TextToImageDemo
import com.shifthackz.aisdv1.test.di.bindingTypes
import com.shifthackz.aisdv1.test.di.concreteServiceKeys
import org.junit.Assert.assertTrue
import org.junit.Test

class DiModuleTest {
    @Test
    fun `given DemoModule, Koin declares its bindings, expected declared lookup contracts`() {
        // Given
        val module = demoModule
        val expectedTypes = setOf(
            TextToImageDemo::class,
            ImageToImageDemo::class,
            DemoDataSerializer::class,
        )

        // When
        val types = module.bindingTypes()
        val concreteKeys = module.concreteServiceKeys(
            TextToImageDemoImpl::class,
            ImageToImageDemoImpl::class,
        )

        // Then
        assertTrue("Missing bindings: ${expectedTypes - types}", types.containsAll(expectedTypes))
        assertTrue("Unexpected implementation keys: $concreteKeys", concreteKeys.isEmpty())
    }
}
